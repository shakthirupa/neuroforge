package com.neuroforge.nexus.service;

import com.neuroforge.nexus.entity.PipelineRun;
import com.neuroforge.nexus.entity.PipelineStatus;
import com.neuroforge.nexus.repository.PipelineRunRepository;
import com.neuroforge.nexus.repository.PipelineRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
public class PipelineSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(PipelineSyncScheduler.class);

    private final PipelineRunRepository runRepo;
    private final PipelineRepository pipelineRepo;
    private final GitHubActionsService github;

    public PipelineSyncScheduler(PipelineRunRepository runRepo, PipelineRepository pipelineRepo,
                                  GitHubActionsService github) {
        this.runRepo = runRepo;
        this.pipelineRepo = pipelineRepo;
        this.github = github;
    }

    @Scheduled(fixedDelay = 30000) // every 30 seconds
    @Transactional
    public void syncRunningPipelines() {
        List<PipelineRun> activeRuns = runRepo.findByStatusInAndGhRunIdNotNull(
            List.of(PipelineStatus.RUNNING, PipelineStatus.PENDING)
        );

        if (activeRuns.isEmpty()) return;

        log.info("Auto-syncing {} active pipeline run(s)...", activeRuns.size());

        for (PipelineRun run : activeRuns) {
            try {
                var pipeline = run.getPipeline();
                GitHubActionsService.RunStatus ghStatus = github.fetchRunStatus(
                    pipeline.getGhOwner(), pipeline.getGhRepo(), run.getGhRunId()
                );

                run.setStatus(ghStatus.status());
                run.setCommitSha(ghStatus.headSha());
                run.setCommitMessage(ghStatus.headMessage());
                run.setGhRunUrl(ghStatus.htmlUrl());

                boolean finished = ghStatus.status() != PipelineStatus.RUNNING
                    && ghStatus.status() != PipelineStatus.PENDING;

                if (finished) {
                    run.setFinishedAt(LocalDateTime.now());
                    if (run.getStartedAt() != null) {
                        long secs = java.time.Duration.between(run.getStartedAt(), run.getFinishedAt()).getSeconds();
                        run.setDurationSeconds((int) secs);
                    }
                    pipeline.setStatus(ghStatus.status());
                    pipelineRepo.save(pipeline);
                    log.info("Run #{} for pipeline '{}' finished with status: {}",
                        run.getBuildNumber(), pipeline.getName(), ghStatus.status());
                }

                runRepo.save(run);
            } catch (Exception e) {
                log.warn("Failed to sync run #{}: {}", run.getBuildNumber(), e.getMessage());
            }
        }
    }
}
