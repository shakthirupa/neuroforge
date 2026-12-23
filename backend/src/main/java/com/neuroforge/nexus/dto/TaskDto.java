package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public class TaskDto {

    public record Request(
            @NotBlank String title,
            String description,
            @NotNull UUID projectId,
            UUID sprintId,
            UUID assigneeId,
            Priority priority,
            TaskStatus status,
            LocalDate dueDate,
            Integer storyPoints,
            Integer estimatedHours,
            Integer actualHours
    ) {}

    public record StatusRequest(TaskStatus status) {}

    public record AssigneeRequest(UUID assigneeId) {}

    public record Response(
            UUID id,
            String title,
            String description,
            UUID projectId,
            String projectName,
            UUID sprintId,
            String sprintName,
            UserProfileDto assignee,
            UserProfileDto createdBy,
            Priority priority,
            TaskStatus status,
            LocalDate dueDate,
            Integer storyPoints,
            Integer estimatedHours,
            Integer actualHours,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            boolean overdue
    ) {
        public static Response from(Task t) {
            boolean overdue = t.getDueDate() != null
                    && t.getStatus() != TaskStatus.DONE
                    && t.getDueDate().isBefore(LocalDate.now());
            return new Response(
                    t.getId(), t.getTitle(), t.getDescription(),
                    t.getProject().getId(), t.getProject().getName(),
                    t.getSprint() != null ? t.getSprint().getId() : null,
                    t.getSprint() != null ? t.getSprint().getName() : null,
                    t.getAssignee() != null ? UserProfileDto.from(t.getAssignee()) : null,
                    UserProfileDto.from(t.getCreatedBy()),
                    t.getPriority(), t.getStatus(),
                    t.getDueDate(), t.getStoryPoints(),
                    t.getEstimatedHours(), t.getActualHours(),
                    t.getCreatedAt(), t.getUpdatedAt(), overdue
            );
        }
    }

    public record CommentRequest(String content) {}

    public record CommentResponse(
            UUID id,
            UserProfileDto author,
            String content,
            LocalDateTime createdAt
    ) {
        public static CommentResponse from(TaskComment c) {
            return new CommentResponse(c.getId(), UserProfileDto.from(c.getAuthor()),
                    c.getContent(), c.getCreatedAt());
        }
    }

    public record ActivityResponse(
            UUID id,
            UserProfileDto actor,
            String action,
            String oldValue,
            String newValue,
            LocalDateTime createdAt
    ) {
        public static ActivityResponse from(TaskActivity a) {
            return new ActivityResponse(a.getId(), UserProfileDto.from(a.getActor()),
                    a.getAction(), a.getOldValue(), a.getNewValue(), a.getCreatedAt());
        }
    }
}
