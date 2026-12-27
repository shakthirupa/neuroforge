package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.ApprovalStatus;
import com.neuroforge.nexus.entity.DeploymentEnvironment;
import com.neuroforge.nexus.entity.PipelineStatus;
import com.neuroforge.nexus.entity.RollbackRecord;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class ReleaseDto {

    public record View(
        UUID id,
        UUID pipelineId,
        String pipelineName,
        String version,
        String releaseName,
        String notes,
        PipelineStatus status,
        String releasedBy,
        boolean rollbackTarget,
        LocalDateTime releasedAt,
        LocalDateTime createdAt,
        boolean critical,
        ApprovalStatus approvalStatus,
        String requestedBy,
        String approvedBy,
        LocalDateTime approvedAt,
        List<String> liveEnvironments
    ) {}

    public record CreateRequest(String version, String releaseName, String notes, Boolean critical) {}

    public record RejectRequest(String reason) {}

    public record DeployRequest(DeploymentEnvironment environment) {}

    public record RollbackRequest(DeploymentEnvironment environment, String reason) {}

    public record Check(String name, boolean passed, String detail) {}

    public record Validation(UUID rollbackId, boolean passed, String summary, List<Check> checks,
                             LocalDateTime validatedAt) {}

    public record RollbackView(
        UUID id,
        String pipelineName,
        String fromVersion,
        String toVersion,
        DeploymentEnvironment environment,
        String reason,
        String triggeredBy,
        String kind,
        Boolean validated,
        String validationSummary,
        LocalDateTime createdAt
    ) {
        public static RollbackView from(RollbackRecord r) {
            return new RollbackView(r.getId(), r.getPipelineName(), r.getFromVersion(), r.getToVersion(),
                r.getEnvironment(), r.getReason(), r.getTriggeredBy(), r.getKind(), r.getValidated(),
                r.getValidationSummary(), r.getCreatedAt());
        }
    }

    public record RollbackResult(RollbackView rollback, Validation validation) {}

    public record DeploymentRow(
        UUID id,
        UUID pipelineId,
        String pipelineName,
        DeploymentEnvironment environment,
        String version,
        PipelineStatus status,
        String deployedBy,
        String rolledBackFrom,
        LocalDateTime deployedAt,
        LocalDateTime createdAt
    ) {}
}
