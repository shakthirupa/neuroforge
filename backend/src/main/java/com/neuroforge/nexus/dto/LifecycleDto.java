package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.*;
import java.time.LocalDateTime;
import java.util.UUID;

public class LifecycleDto {
    public record RequirementRequest(String title, String description, Priority priority, String status) {}
    public record RequirementView(UUID id, String title, String description, Priority priority, String status, LocalDateTime createdAt) {
        public static RequirementView from(Requirement r) { return new RequirementView(r.getId(),r.getTitle(),r.getDescription(),r.getPriority(),r.getStatus(),r.getCreatedAt()); }
    }
    public record TestRequest(String title, String steps, String expected, UUID requirementId) {}
    public record TestView(UUID id, String title, String steps, String expected, UUID requirementId, LocalDateTime createdAt) {
        public static TestView from(TestCase t) { return new TestView(t.getId(),t.getTitle(),t.getSteps(),t.getExpected(),t.getRequirement()==null?null:t.getRequirement().getId(),t.getCreatedAt()); }
    }
    public record ExecutionRequest(String result, String notes) {}
    public record ExecutionView(UUID id, String result, String notes, String executedBy, LocalDateTime executedAt) {
        public static ExecutionView from(TestExecution e) { return new ExecutionView(e.getId(),e.getResult(),e.getNotes(),e.getExecutedBy(),e.getExecutedAt()); }
    }
}
