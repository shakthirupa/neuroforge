package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.RoleChangeRequest;
import com.neuroforge.nexus.dto.RoleInformationDto;
import com.neuroforge.nexus.dto.UserProfileDto;
import com.neuroforge.nexus.entity.Role;
import com.neuroforge.nexus.entity.UserProfile;
import com.neuroforge.nexus.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me/role-information")
    public RoleInformationDto myRoleInformation(@AuthenticationPrincipal Jwt jwt) {
        UserProfile user = userService.findByKeycloakId(jwt.getSubject());
        return userService.getRoleInformation(user);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserProfileDto> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Role role) {
        return userService.searchUsers(search, role);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserProfileDto getById(@PathVariable UUID id) {
        return userService.getById(id);
    }

    @GetMapping("/{id}/role-information")
    @PreAuthorize("hasRole('ADMIN')")
    public RoleInformationDto userRoleInformation(@PathVariable UUID id) {
        UserProfile user = userService.findById(id);
        return userService.getRoleInformation(user);
    }

    @PutMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public UserProfileDto updateRole(@PathVariable UUID id,
                                     @Valid @RequestBody RoleChangeRequest request,
                                     @AuthenticationPrincipal Jwt jwt) {
        UserProfile actor = userService.findByKeycloakId(jwt.getSubject());
        return userService.updateRole(id, request.role(), actor, request.reason());
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public UserProfileDto updateStatus(@PathVariable UUID id, @RequestBody Map<String, Boolean> body) {
        return userService.updateStatus(id, body.get("active"));
    }
}
