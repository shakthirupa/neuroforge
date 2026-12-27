package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.AlertSeverity;
import com.neuroforge.nexus.entity.AlertStatus;
import com.neuroforge.nexus.entity.OpsAlert;
import com.neuroforge.nexus.entity.ReleaseSlot;
import com.neuroforge.nexus.entity.AuditEntry;
import com.neuroforge.nexus.entity.SystemEvent;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class OpsDto {

    public record SlotView(String slot, String version, int trafficPercent, String state,
                           String health, String updatedBy, LocalDateTime updatedAt) {
        public static SlotView from(ReleaseSlot s) {
            return new SlotView(s.getSlotName(), s.getVersion(), s.getTrafficPercent(),
                s.getTrafficPercent() > 0 ? "ACTIVE" : "STANDBY",
                s.getHealth(), s.getUpdatedBy(), s.getUpdatedAt());
        }
    }

    public record ComponentStatus(String component, String status, String details) {}

    public record HealthSummary(
        String overall,
        long uptimeSeconds,
        String apiStatus,
        String dbStatus,
        long dbLatencyMs,
        String streamMode,
        long streamEvents,
        long openAlerts,
        long criticalAlerts,
        List<SlotView> slots,
        List<ComponentStatus> matrix,
        LocalDateTime checkedAt
    ) {}

    public record Metric(String metric, String value, String notes) {}

    public record ResourceSnapshot(
        LocalDateTime collectedAt,
        String prometheusEndpoint,
        boolean up,
        double processCpuPercent,
        double systemCpuPercent,
        long heapUsedMb,
        long heapMaxMb,
        long heapCommittedMb,
        long nonHeapUsedMb,
        double heapPercent,
        int liveThreads,
        int peakThreads,
        int cpuCount,
        boolean dbReachable,
        long dbLatencyMs,
        long osTotalMb,
        long osFreeMb,
        double osMemoryPercent,
        List<Metric> telemetry
    ) {}

    public record AlertView(UUID id, String title, String message, AlertSeverity severity, String source,
                            AlertStatus status, LocalDateTime createdAt, String acknowledgedBy,
                            LocalDateTime acknowledgedAt, String resolvedBy, LocalDateTime resolvedAt) {
        public static AlertView from(OpsAlert a) {
            return new AlertView(a.getId(), a.getTitle(), a.getMessage(), a.getSeverity(), a.getSource(),
                a.getStatus(), a.getCreatedAt(), a.getAcknowledgedBy(), a.getAcknowledgedAt(),
                a.getResolvedBy(), a.getResolvedAt());
        }
    }

    public record AlertRequest(AlertSeverity severity, String title, String message) {}

    public record EventView(Long id, String topic, String type, String severity, String actor,
                            String payload, LocalDateTime createdAt) {
        public static EventView from(SystemEvent e) {
            return new EventView(e.getId(), e.getTopic(), e.getType(), e.getSeverity(), e.getActor(),
                e.getPayload(), e.getCreatedAt());
        }
    }

    public record AuditView(Long id, LocalDateTime createdAt, String actor, String role, String action,
                            String resource, String outcome, String details) {
        public static AuditView from(AuditEntry a) {
            return new AuditView(a.getId(), a.getCreatedAt(), a.getActor(), a.getRole(), a.getAction(),
                a.getResource(), a.getOutcome(), a.getDetails());
        }
    }

    /** One line of the unified log (EVENT or AUDIT). */
    public record LogRow(String kind, Long refId, String reference, LocalDateTime timestamp, String level,
                         String category, String detail, String actor, String outcome) {}

    public record SlotLoadRequest(String version) {}

    // ── Integrations ─────────────────────────────────────────────────────────

    public record ToolStatus(String id, String tool, String status, Map<String, String> details) {}

    public record IntegrationOverview(boolean tokenConfigured, List<ToolStatus> tools, LocalDateTime checkedAt) {}

    public record WebhookRequest(String branch, String version, Boolean simulateSonarFailure,
                                 Long ghRunId, String status, String commitSha, String commitMessage, UUID pipelineId, Integer buildNumber, Integer durationSeconds) {}

    public record WebhookResult(String source, String branch, String version, String status,
                                String qualityGate, String message, LocalDateTime processedAt) {}

    public record SonarSyncRequest(String status, Double coverage) {}

    public record DockerRollbackRequest(String version) {}

    public record DockerRollbackResult(String version, boolean executed, String message, UUID rollbackId) {}
}
