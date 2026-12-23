package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.MilestoneDto;
import com.neuroforge.nexus.service.MilestoneService;
import com.neuroforge.nexus.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/projects/{projectId}/milestones")
public class MilestoneController {

    private final MilestoneService milestoneService;
    private final UserService userService;

    public MilestoneController(MilestoneService milestoneService, UserService userService) {
        this.milestoneService = milestoneService;
        this.userService = userService;
    }

    @GetMapping
    public List<MilestoneDto.Response> list(@PathVariable UUID projectId) {
        return milestoneService.getByProject(projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MilestoneDto.Response create(@PathVariable UUID projectId,
                                        @Valid @RequestBody MilestoneDto.Request request,
                                        @AuthenticationPrincipal Jwt jwt) {
        return milestoneService.create(projectId, request, userService.findByKeycloakId(jwt.getSubject()));
    }

    @PutMapping("/{id}")
    public MilestoneDto.Response update(@PathVariable UUID projectId,
                                        @PathVariable UUID id,
                                        @Valid @RequestBody MilestoneDto.Request request,
                                        @AuthenticationPrincipal Jwt jwt) {
        return milestoneService.update(id, request, userService.findByKeycloakId(jwt.getSubject()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID projectId,
                       @PathVariable UUID id,
                       @AuthenticationPrincipal Jwt jwt) {
        milestoneService.delete(id, userService.findByKeycloakId(jwt.getSubject()));
    }
}
