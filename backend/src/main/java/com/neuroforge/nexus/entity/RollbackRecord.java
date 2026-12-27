package com.neuroforge.nexus.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "rollback_record")
public class RollbackRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "pipeline_id")
    private UUID pipelineId;

    @Column(name = "pipeline_name")
    private String pipelineName;

    @Column(name = "from_version")
    private String fromVersion;

    @Column(name = "to_version", nullable = false)
    private String toVersion;

    @Enumerated(EnumType.STRING)
    private DeploymentEnvironment environment = DeploymentEnvironment.PROD;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "triggered_by")
    private String triggeredBy;

    /** RELEASE (platform rollback) or DOCKER (container rollback). */
    @Column(nullable = false)
    private String kind = "RELEASE";

    /** null = not validated yet. */
    private Boolean validated;

    @Column(name = "validation_summary", columnDefinition = "TEXT")
    private String validationSummary;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public UUID getId() { return id; }
    public UUID getPipelineId() { return pipelineId; }
    public void setPipelineId(UUID pipelineId) { this.pipelineId = pipelineId; }
    public String getPipelineName() { return pipelineName; }
    public void setPipelineName(String pipelineName) { this.pipelineName = pipelineName; }
    public String getFromVersion() { return fromVersion; }
    public void setFromVersion(String fromVersion) { this.fromVersion = fromVersion; }
    public String getToVersion() { return toVersion; }
    public void setToVersion(String toVersion) { this.toVersion = toVersion; }
    public DeploymentEnvironment getEnvironment() { return environment; }
    public void setEnvironment(DeploymentEnvironment environment) { this.environment = environment; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getTriggeredBy() { return triggeredBy; }
    public void setTriggeredBy(String triggeredBy) { this.triggeredBy = triggeredBy; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public Boolean getValidated() { return validated; }
    public void setValidated(Boolean validated) { this.validated = validated; }
    public String getValidationSummary() { return validationSummary; }
    public void setValidationSummary(String validationSummary) { this.validationSummary = validationSummary; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
