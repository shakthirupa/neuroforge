package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.DashboardDto;
import com.neuroforge.nexus.dto.ProjectDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.repository.*;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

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
        boolean isAdmin = caller.getRole() == Role.ADMIN;
        UUID uid = caller.getId();

        // Detect new user: no project memberships and no assigned tasks
        boolean isNewUser = !isAdmin &&
                projectRepo.countForMember(uid) == 0 &&
                taskRepo.countByAssigneeId(uid) == 0;

        if (isNewUser) {
            return new DashboardDto.Summary(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), true);
        }

        long totalUsers    = isAdmin ? userRepo.count() : -1;
        long totalProjects = isAdmin ? projectRepo.count() : projectRepo.countForMember(uid);
        long active        = isAdmin ? projectRepo.countByStatus(ProjectStatus.ACTIVE)        : projectRepo.countByStatusForMember(uid, ProjectStatus.ACTIVE);
        long completed     = isAdmin ? projectRepo.countByStatus(ProjectStatus.COMPLETED)     : projectRepo.countByStatusForMember(uid, ProjectStatus.COMPLETED);
        long onHold        = isAdmin ? projectRepo.countByStatus(ProjectStatus.ON_HOLD)       : projectRepo.countByStatusForMember(uid, ProjectStatus.ON_HOLD);
        long planning      = isAdmin ? projectRepo.countByStatus(ProjectStatus.PLANNING)      : projectRepo.countByStatusForMember(uid, ProjectStatus.PLANNING);
        long totalTeams    = isAdmin ? teamRepo.count() : 0;
        long totalTasks    = isAdmin ? taskRepo.count() : taskRepo.countByAssigneeId(uid);
        long tasksTodo     = isAdmin ? taskRepo.countByStatus(TaskStatus.TODO)        : taskRepo.countByAssigneeIdAndStatus(uid, TaskStatus.TODO);
        long tasksInProg   = isAdmin ? taskRepo.countByStatus(TaskStatus.IN_PROGRESS) : taskRepo.countByAssigneeIdAndStatus(uid, TaskStatus.IN_PROGRESS);
        long tasksDone     = isAdmin ? taskRepo.countByStatus(TaskStatus.DONE)        : taskRepo.countByAssigneeIdAndStatus(uid, TaskStatus.DONE);
        long tasksBlocked  = isAdmin ? taskRepo.countByStatus(TaskStatus.BLOCKED)     : taskRepo.countByAssigneeIdAndStatus(uid, TaskStatus.BLOCKED);
        List<ProjectDto.Response> recent = isAdmin
                ? projectRepo.findTop5ByOrderByCreatedAtDesc().stream().map(ProjectDto.Response::from).toList()
                : projectRepo.findTop5ForMember(uid).stream().map(ProjectDto.Response::from).toList();

        return new DashboardDto.Summary(totalUsers, totalProjects, active, completed, onHold, planning,
                totalTeams, totalTasks, tasksTodo, tasksInProg, tasksDone, tasksBlocked, recent, false);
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
