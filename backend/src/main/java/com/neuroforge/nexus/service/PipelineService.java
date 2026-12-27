package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.PipelineDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class PipelineService {

    private final PipelineRepository pipelineRepo;
    private final PipelineRunRepository runRepo;
    private final DeploymentRepository deploymentRepo;
    private final ProjectRepository projectRepo;
    private final GitHubActionsService github;
    private final AlertService alerts;
    private final StageSyncService stageSync;
    private final ReleaseRepository releaseRepo;

    public PipelineService(PipelineRepository pipelineRepo, PipelineRunRepository runRepo,
                           DeploymentRepository deploymentRepo, ProjectRepository projectRepo,
                           GitHubActionsService github, AlertService alerts, ReleaseRepository releaseRepo, StageSyncService stageSync) {
        this.pipelineRepo = pipelineRepo;
        this.runRepo = runRepo;
        this.deploymentRepo = deploymentRepo;
        this.projectRepo = projectRepo;
        this.stageSync = stageSync; this.github = github; this.alerts = alerts; this.releaseRepo = releaseRepo;
    }

    @Transactional
    public void delete(UUID id) {
        Pipeline p = pipelineRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));
        if (!runRepo.findByPipelineOrderByBuildNumberDesc(p).isEmpty()
            || !deploymentRepo.findByPipelineOrderByCreatedAtDesc(p).isEmpty()
            || !releaseRepo.findByPipelineOrderByCreatedAtDesc(p).isEmpty())
            throw new IllegalStateException("Pipelines with history cannot be deleted.");
        pipelineRepo.delete(p);
    }

    public List<PipelineDto.PipelineSummary> listAll() {
        return pipelineRepo.findAll().stream().map(this::toSummary).toList();
    }

    public PipelineDto.PipelineDetail getDetail(UUID id) {
        Pipeline p = pipelineRepo.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));
        List<PipelineDto.RunSummary> runs = runRepo.findTop10ByPipelineOrderByBuildNumberDesc(p)
            .stream().map(this::toRunSummary).toList();
        List<PipelineDto.DeploymentSummary> deployments = deploymentRepo.findTop10ByPipelineOrderByCreatedAtDesc(p)
            .stream().map(this::toDeploymentSummary).toList();
        return new PipelineDto.PipelineDetail(
            p.getId(), p.getName(), p.getRepository(), p.getBranch(),
            p.getGhOwner(), p.getGhRepo(), p.getGhWorkflowId(),
            p.getProject() != null ? p.getProject().getId() : null,
            p.getProject() != null ? p.getProject().getName() : null,
            p.getStatus(), runs, deployments, p.getCreatedAt(), p.getUpdatedAt()
        );
    }

    @Transactional
    public PipelineDto.PipelineSummary create(PipelineDto.CreateRequest req) {
        Pipeline p = new Pipeline();
        p.setName(req.name());
        p.setGhOwner(req.ghOwner());
        p.setGhRepo(req.ghRepo());
        p.setGhWorkflowId(req.ghWorkflowId());
        p.setBranch(req.branch() != null ? req.branch() : "main");
        p.setRepository(req.ghOwner() + "/" + req.ghRepo());
        p.setStatus(PipelineStatus.PENDING);
        if (req.projectId() != null) {
            projectRepo.findById(req.projectId()).ifPresent(p::setProject);
        }
        p = pipelineRepo.save(p);
        return toSummary(p);
    }

    @Transactional
    public PipelineDto.RunSummary triggerRun(UUID pipelineId, PipelineDto.TriggerRequest req) {
        Pipeline pipeline = pipelineRepo.findById(pipelineId)
            .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));

        String branch = req.branch() != null ? req.branch() : pipeline.getBranch();
        String triggeredBy = req.triggeredBy() != null ? req.triggeredBy() : "manual";

        // Dispatch to GitHub Actions — returns real run_id
        long ghRunId = github.dispatchWorkflow(
            pipeline.getGhOwner(), pipeline.getGhRepo(),
            pipeline.getGhWorkflowId(), branch, triggeredBy
        );

        int nextBuild = runRepo.findMaxBuildNumber(pipeline).orElse(0) + 1;

        PipelineRun run = new PipelineRun();
        run.setPipeline(pipeline);
        run.setBuildNumber(nextBuild);
        run.setStatus(PipelineStatus.RUNNING);
        run.setTriggeredBy(triggeredBy);
        run.setStartedAt(LocalDateTime.now());
        run.setGhRunId(ghRunId);
        run.setGhRunUrl("https://github.com/" + pipeline.getGhOwner() + "/" + pipeline.getGhRepo()
            + "/actions/runs/" + ghRunId);
        run.setStagesJson("[\"Checkout\",\"Build\",\"Test\",\"Deploy\"]");
        run = runRepo.save(run);

        pipeline.setStatus(PipelineStatus.RUNNING);
        pipelineRepo.save(pipeline);

        return toRunSummary(run);
    }

    /**
     * Polls GitHub for the current status of a run and updates the DB.
     */
    @Transactional
    public PipelineDto.RunSummary syncRun(UUID pipelineId, UUID runId) {
        Pipeline pipeline = pipelineRepo.findById(pipelineId)
            .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));
        PipelineRun run = runRepo.findById(runId)
            .orElseThrow(() -> new ResourceNotFoundException("Run not found"));

        if (!run.getPipeline().getId().equals(pipelineId)) throw new ResourceNotFoundException("Run not found in pipeline");
        if (run.getGhRunId() == null) {
            throw new RuntimeException("Run has no GitHub run ID — cannot sync");
        }

        GitHubActionsService.RunStatus ghStatus = github.fetchRunStatus(
            pipeline.getGhOwner(), pipeline.getGhRepo(), run.getGhRunId()
        );

        run.setStatus(ghStatus.status());
        run.setCommitSha(ghStatus.headSha());
        run.setCommitMessage(ghStatus.headMessage());
        run.setGhRunUrl(ghStatus.htmlUrl());

        if (ghStatus.status() != PipelineStatus.RUNNING && ghStatus.status() != PipelineStatus.PENDING) {
            run.setFinishedAt(LocalDateTime.now());
            if (run.getStartedAt() != null) {
                long secs = java.time.Duration.between(run.getStartedAt(), run.getFinishedAt()).getSeconds();
                run.setDurationSeconds((int) secs);
            }
        }
        run = runRepo.save(run);
        stageSync.sync(run);
        if (ghStatus.status() == PipelineStatus.FAILED) alerts.raise(AlertSeverity.CRITICAL, "pipeline:" + pipeline.getId(),
            "Pipeline build failed", pipeline.getName() + " build #" + run.getBuildNumber());
        if (ghStatus.status() == PipelineStatus.SUCCESS) alerts.autoResolve("pipeline:" + pipeline.getId(), "Pipeline build failed");

        // Update pipeline status to reflect latest run
        pipeline.setStatus(ghStatus.status());
        pipelineRepo.save(pipeline);

        return toRunSummary(run);
    }

    @Transactional
    public void cancelRun(UUID pipelineId, UUID runId) {
        Pipeline pipeline = pipelineRepo.findById(pipelineId)
            .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));
        PipelineRun run = runRepo.findById(runId)
            .orElseThrow(() -> new ResourceNotFoundException("Run not found"));

        if (run.getGhRunId() == null) throw new RuntimeException("Run has no GitHub run ID");

        github.cancelRun(pipeline.getGhOwner(), pipeline.getGhRepo(), run.getGhRunId());

        run.setStatus(PipelineStatus.CANCELLED);
        run.setFinishedAt(LocalDateTime.now());
        runRepo.save(run);

        pipeline.setStatus(PipelineStatus.CANCELLED);
        pipelineRepo.save(pipeline);
    }

    @Transactional
    public PipelineDto.DeploymentSummary deploy(UUID pipelineId, PipelineDto.DeployRequest req) {
        Pipeline pipeline = pipelineRepo.findById(pipelineId)
            .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));

        boolean hasSuccessfulBuild = runRepo.findByPipelineOrderByBuildNumberDesc(pipeline)
            .stream().anyMatch(r -> r.getStatus() == PipelineStatus.SUCCESS);
        if (!hasSuccessfulBuild) {
            throw new IllegalStateException("Cannot deploy: no successful build exists for this pipeline.");
        }

        Deployment d = new Deployment();
        d.setPipeline(pipeline);
        d.setEnvironment(req.environment());
        d.setVersion(req.version());
        d.setDeployedBy(req.deployedBy() != null ? req.deployedBy() : "manual");
        d.setStatus(PipelineStatus.SUCCESS);
        d.setDeployedAt(LocalDateTime.now());
        d = deploymentRepo.save(d);

        return toDeploymentSummary(d);
    }

    @Transactional
    public PipelineDto.DeploymentSummary rollback(UUID pipelineId, PipelineDto.RollbackRequest req) {
        Pipeline pipeline = pipelineRepo.findById(pipelineId)
            .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));

        String currentVersion = deploymentRepo.findByPipelineOrderByCreatedAtDesc(pipeline).stream()
            .filter(d -> d.getEnvironment() == DeploymentEnvironment.PROD)
            .findFirst()
            .map(Deployment::getVersion)
            .orElse("unknown");

        Deployment d = new Deployment();
        d.setPipeline(pipeline);
        d.setEnvironment(DeploymentEnvironment.PROD);
        d.setVersion(req.targetVersion());
        d.setDeployedBy(req.deployedBy() != null ? req.deployedBy() : "manual");
        d.setStatus(PipelineStatus.SUCCESS);
        d.setRolledBackFrom(currentVersion);
        d.setDeployedAt(LocalDateTime.now());
        d = deploymentRepo.save(d);

        return toDeploymentSummary(d);
    }

    public List<PipelineDto.DeploymentSummary> listDeployments(UUID pipelineId) {
        Pipeline pipeline = pipelineRepo.findById(pipelineId)
            .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));
        return deploymentRepo.findByPipelineOrderByCreatedAtDesc(pipeline)
            .stream().map(this::toDeploymentSummary).toList();
    }

    public List<PipelineDto.RunSummary> listRuns(UUID pipelineId) {
        Pipeline pipeline = pipelineRepo.findById(pipelineId)
            .orElseThrow(() -> new ResourceNotFoundException("Pipeline not found"));
        return runRepo.findByPipelineOrderByBuildNumberDesc(pipeline)
            .stream().map(this::toRunSummary).toList();
    }

    private static String validArtifactVersion(String version) {
        if (version == null || !version.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,39}"))
            throw new IllegalArgumentException("A valid artifact version is required");
        return version;
    }

    @Transactional
    public void recordJenkinsRun(UUID pipelineId, Integer number, String status, Integer duration, String version) {
        if(pipelineId==null || number==null || number<1) return;
        Pipeline p=pipelineRepo.findById(pipelineId).orElseThrow(()->new ResourceNotFoundException("Pipeline not found"));
        PipelineRun r=runRepo.findByPipelineAndBuildNumber(p,number).orElseGet(PipelineRun::new);
        if(r.getGhRunId()!=null) throw new IllegalArgumentException("Build number belongs to a GitHub run");
        r.setPipeline(p);r.setBuildNumber(number);r.setTriggeredBy("jenkins");
        r.setArtifactVersion(validArtifactVersion(version));
        PipelineStatus state="success".equalsIgnoreCase(status)?PipelineStatus.SUCCESS:PipelineStatus.FAILED;
        r.setStatus(state);r.setFinishedAt(LocalDateTime.now());r.setDurationSeconds(duration);
        runRepo.save(r);p.setStatus(state);pipelineRepo.save(p);
        if(state==PipelineStatus.FAILED) alerts.raise(AlertSeverity.CRITICAL,"pipeline:"+p.getId(),
            "Pipeline build failed",p.getName()+" build #"+number);
        else alerts.autoResolve("pipeline:"+p.getId(),"Pipeline build failed");
    }

    @Transactional
    public void recordExternalRun(UUID pipelineId, Long ghRunId, String status, String sha, String message, String version) {
        if(ghRunId==null || status==null) return;
        if(pipelineId!=null && runRepo.findByGhRunId(ghRunId).isEmpty()) {
            Pipeline p=pipelineRepo.findById(pipelineId).orElseThrow(()->new ResourceNotFoundException("Pipeline not found"));
            PipelineRun r=new PipelineRun();r.setPipeline(p);r.setGhRunId(ghRunId);
            r.setBuildNumber(runRepo.findMaxBuildNumber(p).orElse(0)+1);
            r.setStatus(PipelineStatus.RUNNING);r.setTriggeredBy("ci-webhook");
            r.setGhRunUrl("https://github.com/"+p.getGhOwner()+"/"+p.getGhRepo()+"/actions/runs/"+ghRunId);
            runRepo.save(r);
        }
        if(pipelineId!=null) {
            var r=runRepo.findByGhRunId(ghRunId).orElseThrow();
            if(!r.getPipeline().getId().equals(pipelineId)) throw new IllegalArgumentException("Run belongs to another pipeline");
        }
        runRepo.findByGhRunId(ghRunId).ifPresent(r -> {
            if (version != null && !version.isBlank()) { r.setArtifactVersion(validArtifactVersion(version)); runRepo.save(r); }
        });
        processWebhook(ghRunId,status,sha,message);
    }

    @Transactional
    public void processWebhook(long ghRunId, String status, String commitSha, String commitMessage) {
        runRepo.findByGhRunId(ghRunId).ifPresent(run -> {
            PipelineStatus ps = switch (status.toLowerCase()) {
                case "success"   -> PipelineStatus.SUCCESS;
                case "failure"   -> PipelineStatus.FAILED;
                case "cancelled" -> PipelineStatus.CANCELLED;
                default          -> PipelineStatus.RUNNING;
            };
            run.setStatus(ps);
            if (ps == PipelineStatus.FAILED) alerts.raise(AlertSeverity.CRITICAL, "pipeline:" + run.getPipeline().getId(),
                "Pipeline build failed", run.getPipeline().getName() + " build #" + run.getBuildNumber());
            if (ps == PipelineStatus.SUCCESS) alerts.autoResolve("pipeline:" + run.getPipeline().getId(), "Pipeline build failed");
            if (commitSha != null)     run.setCommitSha(commitSha);
            if (commitMessage != null) run.setCommitMessage(commitMessage);
            if (ps != PipelineStatus.RUNNING && ps != PipelineStatus.PENDING) {
                run.setFinishedAt(LocalDateTime.now());
                if (run.getStartedAt() != null) {
                    long secs = java.time.Duration.between(run.getStartedAt(), run.getFinishedAt()).getSeconds();
                    run.setDurationSeconds((int) secs);
                }
                run.getPipeline().setStatus(ps);
                pipelineRepo.save(run.getPipeline());
            }
            runRepo.save(run);
        });
    }

    // ── Mappers ──────────────────────────────────────────────────────────────

    private PipelineDto.PipelineSummary toSummary(Pipeline p) {
        var latest = runRepo.findLatestByPipeline(p).orElse(null);
        return new PipelineDto.PipelineSummary(
            p.getId(), p.getName(), p.getRepository(), p.getBranch(),
            p.getGhOwner(), p.getGhRepo(), p.getGhWorkflowId(),
            p.getProject() != null ? p.getProject().getId() : null,
            p.getProject() != null ? p.getProject().getName() : null,
            p.getStatus(),
            latest != null ? latest.getBuildNumber() : null,
            latest != null ? latest.getStatus() : null,
            latest != null ? latest.getTriggeredBy() : null,
            latest != null ? latest.getStartedAt() : null,
            latest != null ? latest.getDurationSeconds() : null,
            p.getCreatedAt(), p.getUpdatedAt()
        );
    }

    private PipelineDto.RunSummary toRunSummary(PipelineRun r) {
        return new PipelineDto.RunSummary(
            r.getId(), r.getBuildNumber(), r.getStatus(), r.getTriggeredBy(),
            r.getCommitSha(), r.getCommitMessage(), r.getDurationSeconds(),
            r.getGhRunId(), r.getGhRunUrl(),
            r.getStartedAt(), r.getFinishedAt(), r.getCreatedAt(), stageSync.list(r)
        );
    }

    private PipelineDto.DeploymentSummary toDeploymentSummary(Deployment d) {
        return new PipelineDto.DeploymentSummary(
            d.getId(), d.getEnvironment(), d.getVersion(), d.getDeployedBy(),
            d.getStatus(), d.getRolledBackFrom(), d.getDeployedAt(), d.getCreatedAt()
        );
    }
}

