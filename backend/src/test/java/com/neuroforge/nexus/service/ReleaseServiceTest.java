package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.ReleaseDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReleaseServiceTest {
    private final ReleaseRepository releases = mock(ReleaseRepository.class);
    private final PipelineRepository pipelines = mock(PipelineRepository.class);
    private final DeploymentRepository deployments = mock(DeploymentRepository.class);
    private final PipelineRunRepository runs = mock(PipelineRunRepository.class);
    private final RollbackRecordRepository rollbacks = mock(RollbackRecordRepository.class);
    private final SlotService slots = mock(SlotService.class);
    private final ReleaseService service = new ReleaseService(releases, pipelines, deployments, runs, rollbacks,
        slots, mock(EventService.class), mock(AuditService.class));
    private final UUID id = UUID.randomUUID();

    @Test void rejectsInvalidVersion() {
        assertThrows(IllegalArgumentException.class,
            () -> service.create(id, new ReleaseDto.CreateRequest("../bad", null, null, false)));
        verifyNoInteractions(pipelines);
    }
    @Test void pendingApprovalBlocksDeployment() {
        Release r = new Release(); r.setApprovalStatus(ApprovalStatus.PENDING);
        when(releases.findById(id)).thenReturn(Optional.of(r));
        assertThrows(IllegalStateException.class, () -> service.deploy(id, DeploymentEnvironment.PROD));
        verifyNoInteractions(deployments, slots);
    }
    @Test void requesterCannotApproveOwnCriticalRelease() {
        Release r = new Release(); r.setApprovalStatus(ApprovalStatus.PENDING); r.setRequestedBy("system");
        when(releases.findById(id)).thenReturn(Optional.of(r));
        assertThrows(IllegalStateException.class, () -> service.approve(id, true, null));
    }
    @Test void aDifferentSuccessfulArtifactCannotBeDeployed() {
        Release r = new Release(); r.setVersion("v2"); r.setPipeline(new Pipeline());
        r.setApprovalStatus(ApprovalStatus.NOT_REQUIRED);
        PipelineRun run = new PipelineRun(); run.setStatus(PipelineStatus.SUCCESS); run.setArtifactVersion("v1");
        when(releases.findById(id)).thenReturn(Optional.of(r));
        when(runs.findByPipelineOrderByBuildNumberDesc(r.getPipeline())).thenReturn(java.util.List.of(run));
        assertThrows(IllegalStateException.class, () -> service.deploy(id, DeploymentEnvironment.PROD));
        verifyNoInteractions(slots, deployments);
    }
    @Test void rollbackRequiresSuccessfulDeploymentInSameEnvironment() {
        Release r = new Release(); r.setVersion("v1"); r.setPipeline(new Pipeline());
        when(releases.findById(id)).thenReturn(Optional.of(r));
        assertThrows(IllegalStateException.class, () -> service.rollback(id, DeploymentEnvironment.PROD, "test"));
        verifyNoInteractions(slots);
    }
}

