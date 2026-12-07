package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.AnalyticsDto;
import com.neuroforge.nexus.dto.SprintDto;
import com.neuroforge.nexus.service.AnalyticsService;
import com.neuroforge.nexus.service.SprintService;
import com.neuroforge.nexus.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/sprints")
public class SprintController {

    private final SprintService sprintService;
    private final UserService userService;
    private final AnalyticsService analyticsService;

    public SprintController(SprintService sprintService, UserService userService,
                             AnalyticsService analyticsService) {
        this.sprintService = sprintService;
        this.userService = userService;
        this.analyticsService = analyticsService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SprintDto.Response create(@Valid @RequestBody SprintDto.Request request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return sprintService.create(request, userService.findByKeycloakId(jwt.getSubject()));
    }

    @GetMapping
    public List<SprintDto.Response> list(@RequestParam(required = false) UUID projectId) {
        return sprintService.getAll(projectId);
    }

    @GetMapping("/{id}")
    public SprintDto.Response getById(@PathVariable UUID id) {
        return sprintService.getById(id);
    }

    @PutMapping("/{id}")
    public SprintDto.Response update(@PathVariable UUID id,
                                     @Valid @RequestBody SprintDto.Request request,
                                     @AuthenticationPrincipal Jwt jwt) {
        return sprintService.update(id, request, userService.findByKeycloakId(jwt.getSubject()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        sprintService.delete(id, userService.findByKeycloakId(jwt.getSubject()));
    }

    @PutMapping("/{id}/start")
    public SprintDto.Response start(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return sprintService.start(id, userService.findByKeycloakId(jwt.getSubject()));
    }

    @PutMapping("/{id}/complete")
    public SprintDto.Response complete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return sprintService.complete(id, userService.findByKeycloakId(jwt.getSubject()));
    }

    @PutMapping("/{id}/cancel")
    public SprintDto.Response cancel(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return sprintService.cancel(id, userService.findByKeycloakId(jwt.getSubject()));
    }

    @GetMapping("/{id}/analytics")
    public AnalyticsDto.SprintAnalytics getAnalytics(@PathVariable UUID id) {
        return analyticsService.getSprintAnalytics(id);
    }

    @GetMapping("/{id}/burndown")
    public AnalyticsDto.BurndownChart getBurndown(@PathVariable UUID id) {
        return analyticsService.getBurndown(id);
    }
}
