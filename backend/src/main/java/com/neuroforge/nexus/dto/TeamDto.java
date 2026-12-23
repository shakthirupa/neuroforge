package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.Team;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class TeamDto {

    public record Request(
            @NotBlank String name,
            String description,
            UUID projectId,
            UUID leadId
    ) {}

    public record Response(
            UUID id,
            String name,
            String description,
            ProjectDto.Response project,
            UserProfileDto lead,
            LocalDateTime createdAt,
            int memberCount
    ) {
        public static Response from(Team t, int memberCount) {
            return new Response(
                    t.getId(), t.getName(), t.getDescription(),
                    t.getProject() != null ? ProjectDto.Response.from(t.getProject()) : null,
                    t.getLead() != null ? UserProfileDto.from(t.getLead()) : null,
                    t.getCreatedAt(), memberCount
            );
        }
    }

    public record MemberResponse(
            UUID id,
            UserProfileDto user,
            LocalDateTime joinedAt,
            long taskCount
    ) {}
}
