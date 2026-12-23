package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.PipelineDto;
import com.neuroforge.nexus.entity.PipelineRun;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.PipelineRunRepository;
import com.neuroforge.nexus.service.GitHubActionsService;
import com.neuroforge.nexus.service.PipelineService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/cicd")
public class PipelineController {

    private final PipelineService service;
    private final GitHubActionsService github;
    private final PipelineRunRepository runRepo;

    public PipelineController(PipelineService service, GitHubActionsService github,
                               PipelineRunRepository runRepo) {
        this.service = service;
        this.github = github;
        this.runRepo = runRepo;
    }

    @GetMapping("/pipelines")
    @PreAuthorize("isAuthenticated()")
    public List<PipelineDto.PipelineSummary> listPipelines() {
        return service.listAll();
    }

    @PostMapping("/pipelines")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public PipelineDto.PipelineSummary createPipeline(@RequestBody PipelineDto.CreateRequest req) {
        return service.create(req);
    }

    @GetMapping("/pipelines/{id}")
    @PreAuthorize("isAuthenticated()")
    public PipelineDto.PipelineDetail getPipeline(@PathVariable UUID id) {
        return service.getDetail(id);
    }

    @GetMapping("/pipelines/{id}/runs")
    @PreAuthorize("isAuthenticated()")
    public List<PipelineDto.RunSummary> getRuns(@PathVariable UUID id) {
        return service.listRuns(id);
    }

    @GetMapping("/pipelines/{id}/deployments")
    @PreAuthorize("isAuthenticated()")
    public List<PipelineDto.DeploymentSummary> getDeployments(@PathVariable UUID id) {
        return service.listDeployments(id);
    }

    @PostMapping("/pipelines/{id}/trigger")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER','PROJECT_MANAGER','DEVELOPER')")
    public PipelineDto.RunSummary trigger(@PathVariable UUID id,
                                          @RequestBody(required = false) PipelineDto.TriggerRequest req) {
        if (req == null) req = new PipelineDto.TriggerRequest(null, "manual");
        return service.triggerRun(id, req);
    }

    @PostMapping("/pipelines/{id}/runs/{runId}/sync")
    @PreAuthorize("isAuthenticated()")
    public PipelineDto.RunSummary syncRun(@PathVariable UUID id, @PathVariable UUID runId) {
        return service.syncRun(id, runId);
    }

    @PostMapping("/pipelines/{id}/runs/{runId}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public void cancelRun(@PathVariable UUID id, @PathVariable UUID runId) {
        service.cancelRun(id, runId);
    }

    @PostMapping("/pipelines/{id}/deploy")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public PipelineDto.DeploymentSummary deploy(@PathVariable UUID id,
                                                 @RequestBody PipelineDto.DeployRequest req) {
        return service.deploy(id, req);
    }

    @PostMapping("/pipelines/{id}/rollback")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public PipelineDto.DeploymentSummary rollback(@PathVariable UUID id,
                                                   @RequestBody PipelineDto.RollbackRequest req) {
        return service.rollback(id, req);
    }

    @GetMapping("/deployments")
    @PreAuthorize("isAuthenticated()")
    public List<PipelineDto.DeploymentSummary> allDeployments() {
        return service.listAll().stream()
            .flatMap(p -> service.listDeployments(p.id()).stream())
            .toList();
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestBody WebhookPayload payload) {
        service.processWebhook(payload.ghRunId(), payload.status(), payload.commitSha(), payload.commitMessage());
        return ResponseEntity.ok().build();
    }

    record WebhookPayload(long ghRunId, String status, String commitSha, String commitMessage) {}

    @GetMapping(value = "/runs/{runId}/console", produces = MediaType.TEXT_PLAIN_VALUE)
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<String> getConsole(@PathVariable UUID runId) {
        PipelineRun run = runRepo.findById(runId)
            .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + runId));

        String owner = run.getPipeline().getGhOwner();
        String repo  = run.getPipeline().getGhRepo();

        if (run.getGhRunId() == null) {
            return ResponseEntity.ok(
                "No GitHub Actions run ID linked to build #" + run.getBuildNumber() + ".\n"
                + "This pipeline was created without GitHub details (ghOwner/ghRepo/ghWorkflowId).\n"
                + "Delete this pipeline and recreate it using the New Pipeline form with the correct GitHub fields."
            );
        }

        if (owner == null || owner.isBlank() || repo == null || repo.isBlank()) {
            return ResponseEntity.ok(
                "Pipeline is missing GitHub owner/repo configuration.\n"
                + "Delete this pipeline and recreate it using the New Pipeline form."
            );
        }

        try {
            String logs = github.fetchRunLogs(owner, repo, run.getGhRunId());
            return ResponseEntity.ok(logs);
        } catch (Exception e) {
            return ResponseEntity.ok("[Error fetching logs] " + e.getMessage()
                + "\nDirect link: " + run.getGhRunUrl());
        }
    }
}
