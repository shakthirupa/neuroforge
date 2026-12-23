package com.neuroforge.nexus.dto;

import java.util.List;

public class DashboardDto {

    public record Summary(
            long totalUsers,
            long totalProjects,
            long activeProjects,
            long completedProjects,
            long onHoldProjects,
            long planningProjects,
            long totalTeams,
            long totalTasks,
            long tasksTodo,
            long tasksInProgress,
            long tasksDone,
            long tasksBlocked,
            List<ProjectDto.Response> recentProjects,
            boolean isNewUser
    ) {}

    public record ChartData(String label, long count) {}

    public record DistributionResponse(List<ChartData> data) {}
}
