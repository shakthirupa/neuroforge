package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.Priority;
import com.neuroforge.nexus.entity.Project;
import com.neuroforge.nexus.entity.ProjectStatus;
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
            LocalDateTime updatedAt
    ) {
        public static Response from(Project p) {
            return new Response(p.getId(), p.getName(), p.getDescription(),
                    UserProfileDto.from(p.getOwner()), p.getStatus(), p.getPriority(),
                    p.getStartDate(), p.getEndDate(), p.getCreatedAt(), p.getUpdatedAt());
        }
    }
}
