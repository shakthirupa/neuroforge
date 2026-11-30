package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.AnalyticsDto;
import com.neuroforge.nexus.dto.MemberRequest;
import com.neuroforge.nexus.dto.ProjectDto;
import com.neuroforge.nexus.dto.UserProfileDto;
import com.neuroforge.nexus.entity.ProjectStatus;
import com.neuroforge.nexus.entity.UserProfile;
import com.neuroforge.nexus.service.AnalyticsService;
import com.neuroforge.nexus.service.ProjectService;
import com.neuroforge.nexus.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final UserService userService;
    private final AnalyticsService analyticsService;

    public ProjectController(ProjectService projectService, UserService userService,
                              AnalyticsService analyticsService) {
        this.projectService = projectService;
        this.userService = userService;
        this.analyticsService = analyticsService;
    }

    private UserProfile caller(Authentication auth) {
        return userService.findByKeycloakId((String) auth.getPrincipal());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto.Response create(@Valid @RequestBody ProjectDto.Request request, Authentication auth) {
        return projectService.create(request, caller(auth));
    }

    @GetMapping
    public List<ProjectDto.Response> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) ProjectStatus status,
            Authentication auth) {
        return projectService.search(search, status, caller(auth));
    }

    @GetMapping("/{id}")
    public ProjectDto.Response getById(@PathVariable UUID id, Authentication auth) {
        return projectService.getById(id, caller(auth));
    }

    @PutMapping("/{id}")
    public ProjectDto.Response update(@PathVariable UUID id,
                                      @Valid @RequestBody ProjectDto.Request request,
                                      Authentication auth) {
        return projectService.update(id, request, caller(auth));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, Authentication auth) {
        projectService.delete(id, caller(auth));
    }

    @GetMapping("/{id}/velocity")
    public AnalyticsDto.VelocityChart getVelocity(@PathVariable UUID id) {
        return analyticsService.getVelocity(id);
    }

    @GetMapping("/{id}/members")
    public List<UserProfileDto> getMembers(@PathVariable UUID id, Authentication auth) {
        return projectService.getMembers(id, caller(auth));
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public void addMember(@PathVariable UUID id,
                          @Valid @RequestBody MemberRequest request,
                          Authentication auth) {
        projectService.addMember(id, request.userId(), caller(auth));
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable UUID id,
                             @PathVariable UUID userId,
                             Authentication auth) {
        projectService.removeMember(id, userId, caller(auth));
    }
}
