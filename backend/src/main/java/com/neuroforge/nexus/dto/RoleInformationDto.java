package com.neuroforge.nexus.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record RoleInformationDto(
        UUID userId,
        String fullName,
        String email,
        String assignedRole,
        String roleDisplayName,
        String roleDescription,
        List<String> responsibilities,
        List<String> accessibleModules,
        List<String> permissions,
        List<String> restrictions,
        List<String> approvalRequirements,
        String workflowDescription,
        LocalDateTime lastUpdated
) {}
