package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.MemberRequest;
import com.neuroforge.nexus.dto.TeamDto;
import com.neuroforge.nexus.service.TeamService;
import com.neuroforge.nexus.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/teams")
public class TeamController {

    private final TeamService teamService;
    private final UserService userService;

    public TeamController(TeamService teamService, UserService userService) {
        this.teamService = teamService;
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TeamDto.Response create(@Valid @RequestBody TeamDto.Request request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return teamService.create(request, userService.findByKeycloakId(jwt.getSubject()));
    }

    @GetMapping
    public List<TeamDto.Response> list(@RequestParam(required = false) UUID projectId) {
        return teamService.getAll(projectId);
    }

    @GetMapping("/{id}")
    public TeamDto.Response getById(@PathVariable UUID id) {
        return teamService.getById(id);
    }

    @PutMapping("/{id}")
    public TeamDto.Response update(@PathVariable UUID id,
                                   @Valid @RequestBody TeamDto.Request request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return teamService.update(id, request, userService.findByKeycloakId(jwt.getSubject()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        teamService.delete(id, userService.findByKeycloakId(jwt.getSubject()));
    }

    @GetMapping("/{id}/members")
    public List<TeamDto.MemberResponse> getMembers(@PathVariable UUID id) {
        return teamService.getMembers(id);
    }

    @PostMapping("/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public void addMember(@PathVariable UUID id,
                          @Valid @RequestBody MemberRequest request,
                          @AuthenticationPrincipal Jwt jwt) {
        teamService.addMember(id, request.userId(), userService.findByKeycloakId(jwt.getSubject()));
    }

    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable UUID id,
                             @PathVariable UUID userId,
                             @AuthenticationPrincipal Jwt jwt) {
        teamService.removeMember(id, userId, userService.findByKeycloakId(jwt.getSubject()));
    }
}
