package com.neuroforge.nexus.dto;

import com.neuroforge.nexus.entity.DeploymentEnvironment;
import com.neuroforge.nexus.entity.PipelineStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class PipelineDto {

    public record PipelineSummary(
        UUID id,
        String name,
        String repository,
        String branch,
        String ghOwner,
        String ghRepo,
        String ghWorkflowId,
        UUID projectId,
        String projectName,
        PipelineStatus status,
        Integer latestBuildNumber,
        PipelineStatus latestRunStatus,
        String latestTriggeredBy,
        LocalDateTime latestStartedAt,
        Integer latestDurationSeconds,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
    ) {}

    public record PipelineDetail(
        UUID id,
        String name,
        String repository,
        String branch,
        String ghOwner,
        String ghRepo,
        String ghWorkflowId,
        UUID projectId,
        String projectName,
        PipelineStatus status,
        List<RunSummary> recentRuns,
        List<DeploymentSummary> recentDeployments,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
    ) {}

    public record StageView(UUID id, String name, int stageOrder, PipelineStatus status, Integer durationSeconds,
                            LocalDateTime startedAt, LocalDateTime finishedAt) {}

    public record RunSummary(
        UUID id,
        int buildNumber,
        PipelineStatus status,
        String triggeredBy,
        String commitSha,
        String commitMessage,
        Integer durationSeconds,
        Long ghRunId,
        String ghRunUrl,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        LocalDateTime createdAt,
        List<StageView> stages
    ) {}

    public record DeploymentSummary(
        UUID id,
        DeploymentEnvironment environment,
        String version,
        String deployedBy,
        PipelineStatus status,
        String rolledBackFrom,
        LocalDateTime deployedAt,
        LocalDateTime createdAt
    ) {}

    public record CreateRequest(
        String name,
        String ghOwner,
        String ghRepo,
        String ghWorkflowId,
        String branch,
        UUID projectId
    ) {}

    public record TriggerRequest(String branch, String triggeredBy) {}

    public record DeployRequest(DeploymentEnvironment environment, String version, String deployedBy) {}

    public record RollbackRequest(String targetVersion, String deployedBy) {}
}
