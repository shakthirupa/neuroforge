package com.neuroforge.nexus.service;

import com.neuroforge.nexus.entity.PipelineRun;
import com.neuroforge.nexus.entity.PipelineStage;
import com.neuroforge.nexus.repository.PipelineStageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.ArrayList;

@Service
public class StageSyncService {
    private final GitHubActionsService github;
    private final PipelineStageRepository stages;
    public StageSyncService(GitHubActionsService github, PipelineStageRepository stages) {
        this.github = github; this.stages = stages;
    }
    @Transactional(readOnly=true)
    public java.util.List<com.neuroforge.nexus.dto.PipelineDto.StageView> list(PipelineRun run) {
        return stages.findByPipelineRunOrderByStageOrder(run).stream().map(s ->
            new com.neuroforge.nexus.dto.PipelineDto.StageView(s.getId(), s.getName(), s.getStageOrder(),
                s.getStatus(), s.getDurationSeconds(), s.getStartedAt(), s.getFinishedAt())).toList();
    }
    @Transactional
    public void sync(PipelineRun run) {
        if (run.getGhRunId() == null) return;
        var pipeline = run.getPipeline();
        java.util.List<GitHubActionsService.Step> steps;
        try { steps = github.fetchSteps(pipeline.getGhOwner(), pipeline.getGhRepo(), run.getGhRunId()); }
        catch (IllegalStateException e) { return; }
        var rows = new ArrayList<PipelineStage>();
        int order = 0;
        for (var step : steps) {
            PipelineStage stage = new PipelineStage(); stage.setPipelineRun(run);
            stage.setName(step.name()); stage.setStageOrder(++order); stage.setStatus(step.status());
            stage.setStartedAt(step.startedAt()); stage.setFinishedAt(step.finishedAt());
            if (step.startedAt() != null && step.finishedAt() != null)
                stage.setDurationSeconds((int)Math.max(0, java.time.Duration.between(step.startedAt(), step.finishedAt()).getSeconds()));
            rows.add(stage);
        }
        stages.deleteByPipelineRun(run);
        stages.saveAll(rows);
    }
}
