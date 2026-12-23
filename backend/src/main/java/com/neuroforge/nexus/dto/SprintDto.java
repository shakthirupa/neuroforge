package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.Sprint;
import com.neuroforge.nexus.entity.SprintStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class SprintDto {

    public record Request(
            @NotBlank String name,
            String description,
            String goal,
            @NotNull UUID projectId,
            LocalDate startDate,
            LocalDate endDate
    ) {}

    public record Response(
            UUID id,
            String name,
            String description,
            String goal,
            UUID projectId,
            String projectName,
            LocalDate startDate,
            LocalDate endDate,
            SprintStatus status,
            LocalDateTime createdAt,
            int totalTasks,
            int completedTasks,
            int completionPercentage,
            int totalStoryPoints,
            int completedStoryPoints,
            int remainingStoryPoints
    ) {
        public static Response from(Sprint s, int total, int completed, int totalSP, int completedSP) {
            int pct = totalSP == 0 ? 0 : (int) Math.round(completedSP * 100.0 / totalSP);
            return new Response(
                    s.getId(), s.getName(), s.getDescription(), s.getGoal(),
                    s.getProject().getId(), s.getProject().getName(),
                    s.getStartDate(), s.getEndDate(), s.getStatus(), s.getCreatedAt(),
                    total, completed, pct,
                    totalSP, completedSP, totalSP - completedSP
            );
        }
    }
}
