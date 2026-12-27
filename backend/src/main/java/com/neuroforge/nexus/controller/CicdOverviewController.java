package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.PipelineDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.*;
import com.neuroforge.nexus.service.PipelineService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/cicd")
@PreAuthorize("isAuthenticated()")
@Transactional(readOnly=true)
public class CicdOverviewController {
    private final PipelineService pipelines;
    private final PipelineRunRepository runs;
    private final PipelineStageRepository stages;
    private final DeploymentRepository deployments;
    private final ReleaseRepository releases;
    public CicdOverviewController(PipelineService pipelines, PipelineRunRepository runs, PipelineStageRepository stages,
                                   DeploymentRepository deployments, ReleaseRepository releases) {
        this.pipelines=pipelines; this.runs=runs; this.stages=stages; this.deployments=deployments; this.releases=releases;
    }
    public record StageView(UUID id, String name, int stageOrder, PipelineStatus status, Integer durationSeconds,
                            java.time.LocalDateTime startedAt, java.time.LocalDateTime finishedAt) {}
    @GetMapping("/runs/{id}/stages")
    public List<StageView> stages(@PathVariable UUID id) {
        var run = runs.findById(id).orElseThrow(() -> new ResourceNotFoundException("Run not found"));
        return stages.findByPipelineRunOrderByStageOrder(run).stream().map(s -> new StageView(s.getId(), s.getName(),
            s.getStageOrder(), s.getStatus(), s.getDurationSeconds(), s.getStartedAt(), s.getFinishedAt())).toList();
    }
    public record History(LocalDate date, long total, long success, long failed) {}
    public record Dashboard(int totalPipelines, int totalBuilds, long successfulBuilds, long failedBuilds,
                            long runningBuilds, double successRate, Double avgBuildSeconds,
                            long totalDeployments, long totalReleases, List<History> buildHistory,
                            List<PipelineDto.PipelineSummary> pipelines) {}
    @GetMapping("/dashboard")
    public Dashboard dashboard() {
        var all = runs.findAll();
        var ps = pipelines.listAll();
        long success = all.stream().filter(r -> r.getStatus() == PipelineStatus.SUCCESS).count();
        long failed = all.stream().filter(r -> r.getStatus() == PipelineStatus.FAILED).count();
        long running = all.stream().filter(r -> r.getStatus() == PipelineStatus.RUNNING).count();
        var avg = all.stream().filter(r -> r.getDurationSeconds() != null).mapToInt(PipelineRun::getDurationSeconds).average();
        List<History> history = new ArrayList<>();
        for (int i=6; i>=0; i--) {
            LocalDate date = LocalDate.now().minusDays(i);
            var day = all.stream().filter(r -> r.getCreatedAt()!=null && r.getCreatedAt().toLocalDate().equals(date)).toList();
            history.add(new History(date, day.size(), day.stream().filter(r -> r.getStatus()==PipelineStatus.SUCCESS).count(),
                day.stream().filter(r -> r.getStatus()==PipelineStatus.FAILED).count()));
        }
        return new Dashboard(ps.size(), all.size(), success, failed, running,
            success+failed == 0 ? 0 : 100.0*success/(success+failed), avg.isPresent() ? avg.getAsDouble() : null,
            deployments.count(), releases.count(), history, ps);
    }
}
