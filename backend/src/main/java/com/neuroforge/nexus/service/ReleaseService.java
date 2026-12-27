package com.neuroforge.nexus.service;

import com.neuroforge.nexus.config.CurrentUser;
import com.neuroforge.nexus.dto.ReleaseDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Transactional
public class ReleaseService {
    private final ReleaseRepository releases;
    private final PipelineRepository pipelines;
    private final DeploymentRepository deployments;
    private final PipelineRunRepository runs;
    private final RollbackRecordRepository rollbacks;
    private final SlotService slots;
    private final EventService events;
    private final AuditService audit;

    public ReleaseService(ReleaseRepository releases, PipelineRepository pipelines, DeploymentRepository deployments,
                          PipelineRunRepository runs, RollbackRecordRepository rollbacks, SlotService slots,
                          EventService events, AuditService audit) {
        this.releases = releases; this.pipelines = pipelines; this.deployments = deployments;
        this.runs = runs; this.rollbacks = rollbacks; this.slots = slots; this.events = events; this.audit = audit;
    }
    private Pipeline pipeline(UUID id) {
        return pipelines.findById(id).orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));
    }
    private Release release(UUID id) {
        return releases.findById(id).orElseThrow(() -> new ResourceNotFoundException("Release not found"));
    }
    private void emit(String action, Release r) {
        events.publish("neuroforge.release.v1", action, "INFO", Map.of("releaseId", r.getId().toString(), "version", r.getVersion()));
        audit.allowed(action, "RELEASE:" + r.getId(), r.getVersion());
    }
    private ReleaseDto.View view(Release r) {
        Map<DeploymentEnvironment, String> latest = new LinkedHashMap<>();
        for (Deployment d : deployments.findByPipelineOrderByCreatedAtDesc(r.getPipeline())) {
            if (d.getStatus() == PipelineStatus.SUCCESS) latest.putIfAbsent(d.getEnvironment(), d.getVersion());
        }
        List<String> live = latest.entrySet().stream().filter(e -> r.getVersion().equals(e.getValue()))
            .map(e -> e.getKey().name()).toList();
        return new ReleaseDto.View(r.getId(), r.getPipeline().getId(), r.getPipeline().getName(), r.getVersion(),
            r.getReleaseName(), r.getNotes(), r.getStatus(), r.getReleasedBy(), r.isRollbackTarget(),
            r.getReleasedAt(), r.getCreatedAt(), r.isCritical(), r.getApprovalStatus(), r.getRequestedBy(),
            r.getApprovedBy(), r.getApprovedAt(), live);
    }
    @Transactional(readOnly=true)
    public List<ReleaseDto.View> list(UUID pipelineId) {
        var list = pipelineId == null ? releases.findAllByOrderByCreatedAtDesc()
            : releases.findByPipelineOrderByCreatedAtDesc(pipeline(pipelineId));
        return list.stream().map(this::view).toList();
    }
    public ReleaseDto.View create(UUID pipelineId, ReleaseDto.CreateRequest req) {
        if (req.version() == null || !req.version().matches("[A-Za-z0-9][A-Za-z0-9._-]{0,39}"))
            throw new IllegalArgumentException("A valid version tag is required.");
        Pipeline p = pipeline(pipelineId);
        if (releases.existsByPipelineAndVersion(p, req.version())) throw new IllegalStateException("Version already exists.");
        Release r = new Release();
        r.setPipeline(p); r.setVersion(req.version()); r.setReleaseName(req.releaseName()); r.setNotes(req.notes());
        r.setCritical(Boolean.TRUE.equals(req.critical())); r.setRequestedBy(CurrentUser.email());
        r.setApprovalStatus(r.isCritical() ? ApprovalStatus.PENDING : ApprovalStatus.NOT_REQUIRED);
        r = releases.save(r); emit("RELEASE_CREATED", r);
        return view(r);
    }
    public ReleaseDto.View approve(UUID id, boolean approved, String reason) {
        Release r = release(id);
        if (r.getApprovalStatus() != ApprovalStatus.PENDING) throw new IllegalStateException("Release is not awaiting approval.");
        if (Objects.equals(r.getRequestedBy(), CurrentUser.email())) throw new IllegalStateException("A different user must review this release.");
        r.setApprovalStatus(approved ? ApprovalStatus.APPROVED : ApprovalStatus.REJECTED);
        r.setApprovedBy(CurrentUser.email()); r.setApprovedAt(LocalDateTime.now());
        r = releases.save(r); emit(approved ? "RELEASE_APPROVED" : "RELEASE_REJECTED", r);
        if (!approved) audit.allowed("RELEASE_REJECTION_REASON", "RELEASE:" + id, reason);
        return view(r);
    }
    public ReleaseDto.DeploymentRow deploy(UUID id, DeploymentEnvironment env) {
        Release r = release(id);
        if (env == null) throw new IllegalArgumentException("Environment is required.");
        if (r.getApprovalStatus() == ApprovalStatus.PENDING || r.getApprovalStatus() == ApprovalStatus.REJECTED)
            throw new IllegalStateException("Release requires approval.");
        Pipeline p = r.getPipeline();
        if (runs.findByPipelineOrderByBuildNumberDesc(p).stream().noneMatch(x -> x.getStatus() == PipelineStatus.SUCCESS && r.getVersion().equals(x.getArtifactVersion())))
            throw new IllegalStateException("A successful pipeline build for this exact artifact version is required.");
        if (env == DeploymentEnvironment.PROD) slots.ensureActive(r.getVersion(), "SLOT_PROMOTED");
        Deployment d = saveDeployment(p, r.getVersion(), env, null);
        r.setStatus(PipelineStatus.SUCCESS); r.setReleasedBy(CurrentUser.email()); r.setReleasedAt(LocalDateTime.now());
        r.setRollbackTarget(true); releases.save(r); emit("RELEASE_DEPLOYED", r);
        return row(d);
    }
    private Deployment saveDeployment(Pipeline p, String version, DeploymentEnvironment env, String from) {
        Deployment d = new Deployment(); d.setPipeline(p); d.setVersion(version); d.setEnvironment(env);
        d.setDeployedBy(CurrentUser.email()); d.setStatus(PipelineStatus.SUCCESS); d.setDeployedAt(LocalDateTime.now());
        d.setRolledBackFrom(from); return deployments.save(d);
    }
    private ReleaseDto.DeploymentRow row(Deployment d) {
        return new ReleaseDto.DeploymentRow(d.getId(), d.getPipeline().getId(), d.getPipeline().getName(),
            d.getEnvironment(), d.getVersion(), d.getStatus(), d.getDeployedBy(), d.getRolledBackFrom(),
            d.getDeployedAt(), d.getCreatedAt());
    }
    public ReleaseDto.RollbackResult rollback(UUID id, DeploymentEnvironment env, String reason) {
        Release r = release(id);
        if (env == null) throw new IllegalArgumentException("Environment is required.");
        Pipeline p = r.getPipeline();
        List<Deployment> history = deployments.findByPipelineOrderByCreatedAtDesc(p).stream()
            .filter(d -> d.getEnvironment() == env && d.getStatus() == PipelineStatus.SUCCESS).toList();
        if (history.isEmpty() || history.stream().noneMatch(d -> d.getVersion().equals(r.getVersion())))
            throw new IllegalStateException("Target must have been deployed successfully to this environment.");
        String from = history.get(0).getVersion();
        if (from.equals(r.getVersion())) throw new IllegalStateException("Target is already active.");
        if (env == DeploymentEnvironment.PROD) slots.ensureActive(r.getVersion(), "SLOT_ROLLED_BACK");
        saveDeployment(p, r.getVersion(), env, from);
        RollbackRecord rec = new RollbackRecord(); rec.setPipelineId(p.getId()); rec.setPipelineName(p.getName());
        rec.setFromVersion(from); rec.setToVersion(r.getVersion()); rec.setEnvironment(env); rec.setReason(reason);
        rec.setTriggeredBy(CurrentUser.email()); rec = rollbacks.save(rec);
        emit("RELEASE_ROLLED_BACK", r);
        ReleaseDto.Validation validation = validate(rec.getId());
        return new ReleaseDto.RollbackResult(ReleaseDto.RollbackView.from(rec), validation);
    }
    public ReleaseDto.Validation validate(UUID id) {
        RollbackRecord r = rollbacks.findById(id).orElseThrow(() -> new ResourceNotFoundException("Rollback not found"));
        if (!"RELEASE".equals(r.getKind()) || r.getPipelineId() == null)
            throw new IllegalStateException("Only platform release rollbacks can be validated here.");
        var history = deployments.findByPipelineOrderByCreatedAtDesc(pipeline(r.getPipelineId())).stream()
            .filter(d -> d.getEnvironment() == r.getEnvironment() && d.getStatus() == PipelineStatus.SUCCESS).toList();
        boolean current = !history.isEmpty() && history.get(0).getVersion().equals(r.getToVersion());
        boolean healthy = r.getEnvironment() != DeploymentEnvironment.PROD ||
            slots.productionHealthy(r.getToVersion());
        var checks = List.of(new ReleaseDto.Check("Deployment history", current, "Target is the latest successful deployment"),
            new ReleaseDto.Check("Production slot", healthy, "Production slot matches and is healthy when applicable"));
        boolean passed = current && healthy;
        String summary = passed ? "Rollback validated" : "Rollback validation failed";
        r.setValidated(passed); r.setValidationSummary(summary); rollbacks.save(r);
        audit.allowed("ROLLBACK_VALIDATED", "ROLLBACK:" + id, summary);
        return new ReleaseDto.Validation(id, passed, summary, checks, LocalDateTime.now());
    }
    @Transactional(readOnly=true)
    public List<ReleaseDto.RollbackView> rollbackHistory() {
        return rollbacks.findAll().stream().sorted(Comparator.comparing(RollbackRecord::getCreatedAt).reversed())
            .map(ReleaseDto.RollbackView::from).toList();
    }
    @Transactional(readOnly=true)
    public List<ReleaseDto.DeploymentRow> deploymentHistory() {
        return deployments.findAllByOrderByCreatedAtDesc().stream().map(this::row).toList();
    }
}


