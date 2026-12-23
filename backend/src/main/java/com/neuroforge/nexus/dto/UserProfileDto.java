package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.Role;
import com.neuroforge.nexus.entity.UserProfile;

import java.time.LocalDateTime;
import java.util.UUID;

public record UserProfileDto(
        UUID id,
        String keycloakUserId,
        String fullName,
        String email,
        Role role,
        boolean active,
        LocalDateTime createdAt
) {
    public static UserProfileDto from(UserProfile u) {
        return new UserProfileDto(u.getId(), u.getKeycloakUserId(), u.getFullName(),
                u.getEmail(), u.getRole(), u.isActive(), u.getCreatedAt());
    }
}
