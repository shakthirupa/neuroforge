package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.AnalyticsDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.ProjectRepository;
import com.neuroforge.nexus.repository.SprintRepository;
import com.neuroforge.nexus.repository.TaskRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class AnalyticsService {

    private final SprintRepository sprintRepo;
    private final TaskRepository taskRepo;
    private final ProjectRepository projectRepo;

    public AnalyticsService(SprintRepository sprintRepo, TaskRepository taskRepo,
                             ProjectRepository projectRepo) {
        this.sprintRepo = sprintRepo;
        this.taskRepo = taskRepo;
        this.projectRepo = projectRepo;
    }

    public AnalyticsDto.SprintAnalytics getSprintAnalytics(UUID sprintId) {
        Sprint sprint = sprintRepo.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found: " + sprintId));
        List<Task> tasks = taskRepo.findBySprintId(sprintId);

        int committed = tasks.stream().mapToInt(t -> t.getStoryPoints() != null ? t.getStoryPoints() : 0).sum();
        int completed = tasks.stream()
                .filter(t -> t.getStatus() == TaskStatus.DONE)
                .mapToInt(t -> t.getStoryPoints() != null ? t.getStoryPoints() : 0).sum();
        int remaining = committed - completed;
        double velocity = committed == 0 ? 0.0 : Math.round(completed * 100.0 / committed) / 100.0;

        int totalTasks = tasks.size();
        int completedTasks = (int) tasks.stream().filter(t -> t.getStatus() == TaskStatus.DONE).count();
        int inProgressTasks = (int) tasks.stream().filter(t -> t.getStatus() == TaskStatus.IN_PROGRESS).count();
        int blockedTasks = (int) tasks.stream().filter(t -> t.getStatus() == TaskStatus.BLOCKED).count();
        int pct = committed == 0 ? 0 : (int) Math.round(completed * 100.0 / committed);

        return new AnalyticsDto.SprintAnalytics(
                sprint.getId(), sprint.getName(), sprint.getProject().getName(),
                committed, completed, remaining, velocity, pct,
                totalTasks, completedTasks, inProgressTasks, blockedTasks
        );
    }

    public AnalyticsDto.BurndownChart getBurndown(UUID sprintId) {
        Sprint sprint = sprintRepo.findById(sprintId)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found: " + sprintId));

        List<Task> tasks = taskRepo.findBySprintId(sprintId);
        int totalPoints = tasks.stream().mapToInt(t -> t.getStoryPoints() != null ? t.getStoryPoints() : 0).sum();

        LocalDate start = sprint.getStartDate();
        LocalDate end = sprint.getEndDate();

        if (start == null || end == null || !end.isAfter(start)) {
            return new AnalyticsDto.BurndownChart(sprint.getId(), sprint.getName(), totalPoints, List.of());
        }

        long totalDays = ChronoUnit.DAYS.between(start, end);
        LocalDate today = LocalDate.now();

        List<AnalyticsDto.BurndownPoint> points = new ArrayList<>();
        for (long day = 0; day <= totalDays; day++) {
            LocalDate date = start.plusDays(day);
            double ideal = totalPoints * (1.0 - (double) day / totalDays);

            // Actual: count remaining points for tasks not yet done as of this date
            // We use updatedAt to approximate when tasks were completed
            double actual;
            if (date.isAfter(today)) {
                // Future dates: don't project actual
                actual = -1; // sentinel: frontend will not draw actual line beyond today
            } else {
                // Count points of tasks that were NOT done by this date
                // Since we don't store per-day snapshots, we use current state for past dates
                // Tasks DONE contribute 0 remaining; others contribute their points
                // This gives the current actual remaining as of today for all past dates
                // For a real burndown we'd need daily snapshots; this is the best approximation
                int completedByDate = tasks.stream()
                        .filter(t -> t.getStatus() == TaskStatus.DONE
                                && t.getUpdatedAt() != null
                                && !t.getUpdatedAt().toLocalDate().isAfter(date))
                        .mapToInt(t -> t.getStoryPoints() != null ? t.getStoryPoints() : 0)
                        .sum();
                actual = totalPoints - completedByDate;
            }
            points.add(new AnalyticsDto.BurndownPoint(date, Math.round(ideal * 10.0) / 10.0, actual));
        }

        return new AnalyticsDto.BurndownChart(sprint.getId(), sprint.getName(), totalPoints, points);
    }

    public AnalyticsDto.VelocityChart getVelocity(UUID projectId) {
        projectRepo.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));

        List<Sprint> sprints = sprintRepo.findByProjectId(projectId);
        List<AnalyticsDto.VelocityEntry> entries = new ArrayList<>();

        for (Sprint sprint : sprints) {
            List<Task> tasks = taskRepo.findBySprintId(sprint.getId());
            int committed = tasks.stream().mapToInt(t -> t.getStoryPoints() != null ? t.getStoryPoints() : 0).sum();
            int completed = tasks.stream()
                    .filter(t -> t.getStatus() == TaskStatus.DONE)
                    .mapToInt(t -> t.getStoryPoints() != null ? t.getStoryPoints() : 0).sum();
            int remaining = committed - completed;
            double velocity = committed == 0 ? 0.0 : Math.round(completed * 100.0 / committed) / 100.0;
            int pct = committed == 0 ? 0 : (int) Math.round(completed * 100.0 / committed);
            entries.add(new AnalyticsDto.VelocityEntry(
                    sprint.getId(), sprint.getName(), committed, completed, remaining, velocity, pct));
        }

        double avgVelocity = entries.isEmpty() ? 0.0 :
                entries.stream().mapToDouble(AnalyticsDto.VelocityEntry::completedPoints).average().orElse(0.0);

        String projectName = sprints.isEmpty() ? "" : sprints.get(0).getProject().getName();
        return new AnalyticsDto.VelocityChart(projectId, projectName,
                Math.round(avgVelocity * 10.0) / 10.0, entries);
    }
}
