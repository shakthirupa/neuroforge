package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.DashboardDto;
import com.neuroforge.nexus.dto.ProjectDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.repository.*;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class DashboardService {

    private final ProjectRepository projectRepo;
    private final UserProfileRepository userRepo;
    private final TaskRepository taskRepo;
    private final TeamRepository teamRepo;

    public DashboardService(ProjectRepository projectRepo, UserProfileRepository userRepo,
                            TaskRepository taskRepo, TeamRepository teamRepo) {
        this.projectRepo = projectRepo;
        this.userRepo = userRepo;
        this.taskRepo = taskRepo;
        this.teamRepo = teamRepo;
    }

    public DashboardDto.Summary getSummary(UserProfile caller) {
        long totalUsers = caller.getRole() == Role.ADMIN ? userRepo.count() : -1;
        long totalProjects = projectRepo.count();
        long active = projectRepo.countByStatus(ProjectStatus.ACTIVE);
        long completed = projectRepo.countByStatus(ProjectStatus.COMPLETED);
        long onHold = projectRepo.countByStatus(ProjectStatus.ON_HOLD);
        long planning = projectRepo.countByStatus(ProjectStatus.PLANNING);
        long totalTeams = teamRepo.count();
        long totalTasks = taskRepo.count();
        long tasksTodo = taskRepo.countByStatus(TaskStatus.TODO);
        long tasksInProgress = taskRepo.countByStatus(TaskStatus.IN_PROGRESS);
        long tasksDone = taskRepo.countByStatus(TaskStatus.DONE);
        long tasksBlocked = taskRepo.countByStatus(TaskStatus.BLOCKED);
        List<ProjectDto.Response> recent = projectRepo.findTop5ByOrderByCreatedAtDesc()
                .stream().map(ProjectDto.Response::from).toList();
        return new DashboardDto.Summary(totalUsers, totalProjects, active, completed, onHold, planning,
                totalTeams, totalTasks, tasksTodo, tasksInProgress, tasksDone, tasksBlocked, recent);
    }

    public DashboardDto.DistributionResponse getProjectStatusDistribution() {
        List<DashboardDto.ChartData> data = projectRepo.countByStatus().stream()
                .map(row -> new DashboardDto.ChartData(row[0].toString(), ((Number) row[1]).longValue()))
                .toList();
        return new DashboardDto.DistributionResponse(data);
    }

    public DashboardDto.DistributionResponse getUserRoleDistribution() {
        List<DashboardDto.ChartData> data = userRepo.countByRole().stream()
                .map(row -> new DashboardDto.ChartData(row[0].toString(), ((Number) row[1]).longValue()))
                .toList();
        return new DashboardDto.DistributionResponse(data);
    }

    public DashboardDto.DistributionResponse getTaskStatusDistribution() {
        List<DashboardDto.ChartData> data = taskRepo.countByStatus().stream()
                .map(row -> new DashboardDto.ChartData(row[0].toString(), ((Number) row[1]).longValue()))
                .toList();
        return new DashboardDto.DistributionResponse(data);
    }
}
