package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.SprintDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ConflictException;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.ProjectRepository;
import com.neuroforge.nexus.repository.SprintRepository;
import com.neuroforge.nexus.repository.TaskRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class SprintService {

    private final SprintRepository sprintRepo;
    private final ProjectRepository projectRepo;
    private final TaskRepository taskRepo;

    public SprintService(SprintRepository sprintRepo, ProjectRepository projectRepo,
                         TaskRepository taskRepo) {
        this.sprintRepo = sprintRepo;
        this.projectRepo = projectRepo;
        this.taskRepo = taskRepo;
    }

    @Transactional
    public SprintDto.Response create(SprintDto.Request req, UserProfile caller) {
        assertManagerAccess(caller);
        validateDates(req.startDate(), req.endDate());
        Project project = projectRepo.findById(req.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        Sprint sprint = new Sprint();
        sprint.setName(req.name());
        sprint.setDescription(req.description());
        sprint.setGoal(req.goal());
        sprint.setProject(project);
        sprint.setStartDate(req.startDate());
        sprint.setEndDate(req.endDate());
        return toResponse(sprintRepo.save(sprint));
    }

    public List<SprintDto.Response> getAll(UUID projectId) {
        List<Sprint> sprints = projectId != null
                ? sprintRepo.findByProjectId(projectId)
                : sprintRepo.findAll();
        return sprints.stream().map(this::toResponse).toList();
    }

    public SprintDto.Response getById(UUID id) {
        return toResponse(findById(id));
    }

    @Transactional
    public SprintDto.Response update(UUID id, SprintDto.Request req, UserProfile caller) {
        assertManagerAccess(caller);
        Sprint sprint = findById(id);
        if (sprint.getStatus() == SprintStatus.COMPLETED || sprint.getStatus() == SprintStatus.CANCELLED) {
            throw new IllegalStateException("Cannot edit a completed or cancelled sprint");
        }
        validateDates(req.startDate(), req.endDate());
        sprint.setName(req.name());
        sprint.setDescription(req.description());
        sprint.setGoal(req.goal());
        sprint.setStartDate(req.startDate());
        sprint.setEndDate(req.endDate());
        return toResponse(sprintRepo.save(sprint));
    }

    @Transactional
    public void delete(UUID id, UserProfile caller) {
        assertManagerAccess(caller);
        Sprint sprint = findById(id);
        if (sprint.getStatus() == SprintStatus.ACTIVE) {
            throw new IllegalStateException("Cannot delete an active sprint");
        }
        sprintRepo.delete(sprint);
    }

    @Transactional
    public SprintDto.Response start(UUID id, UserProfile caller) {
        assertManagerAccess(caller);
        Sprint sprint = findById(id);
        if (sprint.getStatus() != SprintStatus.PLANNED) {
            throw new IllegalStateException("Only PLANNED sprints can be started");
        }
        List<Sprint> active = sprintRepo.findByProjectIdAndStatus(sprint.getProject().getId(), SprintStatus.ACTIVE);
        if (!active.isEmpty()) {
            throw new ConflictException("Project already has an active sprint");
        }
        sprint.setStatus(SprintStatus.ACTIVE);
        return toResponse(sprintRepo.save(sprint));
    }

    @Transactional
    public SprintDto.Response complete(UUID id, UserProfile caller) {
        assertManagerAccess(caller);
        Sprint sprint = findById(id);
        if (sprint.getStatus() != SprintStatus.ACTIVE) {
            throw new IllegalStateException("Only ACTIVE sprints can be completed");
        }
        sprint.setStatus(SprintStatus.COMPLETED);
        return toResponse(sprintRepo.save(sprint));
    }

    @Transactional
    public SprintDto.Response cancel(UUID id, UserProfile caller) {
        assertManagerAccess(caller);
        Sprint sprint = findById(id);
        if (sprint.getStatus() == SprintStatus.COMPLETED || sprint.getStatus() == SprintStatus.CANCELLED) {
            throw new IllegalStateException("Sprint is already completed or cancelled");
        }
        sprint.setStatus(SprintStatus.CANCELLED);
        return toResponse(sprintRepo.save(sprint));
    }

    public SprintDto.Response toResponse(Sprint s) {
        List<Task> tasks = taskRepo.findBySprintId(s.getId());
        int total = tasks.size();
        int completed = (int) tasks.stream().filter(t -> t.getStatus() == TaskStatus.DONE).count();
        int totalSP = tasks.stream().mapToInt(t -> t.getStoryPoints() != null ? t.getStoryPoints() : 0).sum();
        int completedSP = tasks.stream()
                .filter(t -> t.getStatus() == TaskStatus.DONE)
                .mapToInt(t -> t.getStoryPoints() != null ? t.getStoryPoints() : 0).sum();
        return SprintDto.Response.from(s, total, completed, totalSP, completedSP);
    }

    public Sprint findById(UUID id) {
        return sprintRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sprint not found: " + id));
    }

    private void assertManagerAccess(UserProfile caller) {
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.PROJECT_MANAGER
                || caller.getRole() == Role.SCRUM_MASTER) return;
        throw new AccessDeniedException("Insufficient permissions");
    }

    private void validateDates(java.time.LocalDate start, java.time.LocalDate end) {
        if (end != null && start != null && !end.isAfter(start)) {
            throw new IllegalArgumentException("End date must be after start date");
        }
    }
}
