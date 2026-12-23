package com.neuroforge.nexus.service;

import com.neuroforge.nexus.entity.PipelineRun;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.PipelineRunRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.UUID;

@Service
public class LogService {

    private final PipelineRunRepository runRepo;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${github.token:}")
    private String githubToken;

    @Value("${github.repo:}")
    private String githubRepo; // e.g. "myorg/myrepo"

    public LogService(PipelineRunRepository runRepo) {
        this.runRepo = runRepo;
    }

    public String getConsoleLog(UUID runId) {
        PipelineRun run = runRepo.findById(runId)
            .orElseThrow(() -> new ResourceNotFoundException("Run not found: " + runId));

        // If we have a GitHub Actions run ID, fetch real logs
        if (run.getGhRunId() != null && !githubToken.isBlank() && !githubRepo.isBlank()) {
            return fetchGitHubLogs(run.getGhRunId());
        }

        // If we have a GitHub run URL, return it as a redirect hint
        if (run.getGhRunUrl() != null) {
            return "[GitHub Actions] View full logs at: " + run.getGhRunUrl();
        }

        // Fallback: build log from stored stage data
        return buildFallbackLog(run);
    }

    private String fetchGitHubLogs(long ghRunId) {
        try {
            String url = "https://api.github.com/repos/" + githubRepo + "/actions/runs/" + ghRunId + "/logs";
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Bearer " + githubToken);
            headers.set("Accept", "application/vnd.github+json");
            headers.set("X-GitHub-Api-Version", "2022-11-28");

            ResponseEntity<String> response = restTemplate.exchange(
                url, HttpMethod.GET, new HttpEntity<>(headers), String.class);

            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                return response.getBody();
            }
            return "[GitHub] Log download returned status: " + response.getStatusCode();
        } catch (Exception e) {
            return "[GitHub] Could not fetch logs: " + e.getMessage();
        }
    }

    private String buildFallbackLog(PipelineRun run) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== NeuroForge Nexus — Build #").append(run.getBuildNumber()).append(" ===\n");
        sb.append("Status      : ").append(run.getStatus()).append("\n");
        sb.append("Triggered by: ").append(run.getTriggeredBy()).append("\n");
        if (run.getCommitSha() != null)
            sb.append("Commit      : ").append(run.getCommitSha()).append("\n");
        if (run.getCommitMessage() != null)
            sb.append("Message     : ").append(run.getCommitMessage()).append("\n");
        if (run.getStartedAt() != null)
            sb.append("Started     : ").append(run.getStartedAt()).append("\n");
        if (run.getFinishedAt() != null)
            sb.append("Finished    : ").append(run.getFinishedAt()).append("\n");
        if (run.getDurationSeconds() != null)
            sb.append("Duration    : ").append(run.getDurationSeconds()).append("s\n");
        if (run.getGhRunUrl() != null)
            sb.append("\nGitHub Run  : ").append(run.getGhRunUrl()).append("\n");
        sb.append("\nNo direct log access configured.\n");
        sb.append("Set github.token + github.repo in application.properties for real GitHub Actions logs.\n");
        sb.append("Or ensure Jenkins consoleText endpoint is accessible.\n");
        return sb.toString();
    }
}
