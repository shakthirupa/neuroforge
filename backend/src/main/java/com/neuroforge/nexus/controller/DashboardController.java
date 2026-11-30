package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.DashboardDto;
import com.neuroforge.nexus.service.DashboardService;
import com.neuroforge.nexus.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;
    private final UserService userService;

    public DashboardController(DashboardService dashboardService, UserService userService) {
        this.dashboardService = dashboardService;
        this.userService = userService;
    }

    @GetMapping("/summary")
    public DashboardDto.Summary summary(Authentication auth) {
        return dashboardService.getSummary(userService.findByKeycloakId((String) auth.getPrincipal()));
    }

    @GetMapping("/project-status")
    public DashboardDto.DistributionResponse projectStatus() {
        return dashboardService.getProjectStatusDistribution();
    }

    @GetMapping("/user-distribution")
    public DashboardDto.DistributionResponse userDistribution() {
        return dashboardService.getUserRoleDistribution();
    }

    @GetMapping("/task-statistics")
    public DashboardDto.DistributionResponse taskStatistics() {
        return dashboardService.getTaskStatusDistribution();
    }
}
