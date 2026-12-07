package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.Milestone;
import com.neuroforge.nexus.entity.MilestoneStatus;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;
import java.util.UUID;

public class MilestoneDto {

    public record Request(
            @NotBlank String name,
            LocalDate dueDate,
            MilestoneStatus status
    ) {}

    public record Response(
            UUID id,
            UUID projectId,
            String name,
            LocalDate dueDate,
            MilestoneStatus status
    ) {
        public static Response from(Milestone m) {
            return new Response(m.getId(), m.getProject().getId(), m.getName(), m.getDueDate(), m.getStatus());
        }
    }
}
