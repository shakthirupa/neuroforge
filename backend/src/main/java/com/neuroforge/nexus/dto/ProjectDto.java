package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.Priority;
import com.neuroforge.nexus.entity.Project;
import com.neuroforge.nexus.entity.ProjectStatus;
import com.neuroforge.nexus.entity.Team;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class ProjectDto {

    public record Request(
            @NotBlank String name,
            String description,
            ProjectStatus status,
            Priority priority,
            LocalDate startDate,
            LocalDate endDate
    ) {}

    public record Response(
            UUID id,
            String name,
            String description,
            UserProfileDto owner,
            ProjectStatus status,
            Priority priority,
            LocalDate startDate,
            LocalDate endDate,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            TeamSummary team
    ) {
        public record TeamSummary(UUID id, String name, UserProfileDto lead) {}

        public static Response from(Project p) {
            return from(p, null);
        }

        public static Response from(Project p, Team team) {
            TeamSummary teamSummary = team == null ? null : new TeamSummary(
                    team.getId(), team.getName(),
                    team.getLead() != null ? UserProfileDto.from(team.getLead()) : null
            );
            return new Response(p.getId(), p.getName(), p.getDescription(),
                    UserProfileDto.from(p.getOwner()), p.getStatus(), p.getPriority(),
                    p.getStartDate(), p.getEndDate(), p.getCreatedAt(), p.getUpdatedAt(),
                    teamSummary);
        }
    }
}
