package com.neuroforge.nexus.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuroforge.nexus.entity.PipelineStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@Service
public class GitHubActionsService {

    @Value("${github.token:}")
    private String token;

    private final HttpClient http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();
    private final ObjectMapper mapper = new ObjectMapper();

    private static final String BASE = "https://api.github.com";

    /**
     * Dispatches a workflow_dispatch event.
     * Returns the run_id of the triggered run (fetched by polling latest runs).
     */
    public long dispatchWorkflow(String owner, String repo, String workflowId, String branch, String triggeredBy) {
        if (token == null || token.isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                "GitHub token is missing. Set GITHUB_TOKEN before starting the backend.");
        }
        try {
            String url = BASE + "/repos/" + owner + "/" + repo + "/actions/workflows/" + workflowId + "/dispatches";
            String body = mapper.writeValueAsString(Map.of("ref", branch));
            HttpResponse<String> res = http.send(buildRequest("POST", url, body), HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 200) {
                long runId = mapper.readTree(res.body()).path("workflow_run_id").asLong();
                if (runId > 0) return runId;
            } else if (res.statusCode() != 204) {
                String detail = switch (res.statusCode()) {
                    case 401 -> "GitHub rejected the token. Check that GITHUB_TOKEN is valid.";
                    case 403 -> "GitHub denied the request. Check Actions write permission and repository access.";
                    case 404 -> "GitHub could not find the repository or workflow, or the token cannot access it.";
                    case 422 -> "GitHub rejected the branch or workflow dispatch settings.";
                    default -> "GitHub could not dispatch the workflow (HTTP " + res.statusCode() + ").";
                };
                throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_GATEWAY, detail);
            }
            // Older API responses do not include the run ID.
            Thread.sleep(5000);
            return fetchLatestRunId(owner, repo, workflowId, branch);
        } catch (org.springframework.web.server.ResponseStatusException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("GitHub dispatch was interrupted.", e);
        } catch (Exception e) {
            throw new IllegalStateException("Could not communicate with GitHub Actions.", e);
        }
    }
    /**
     * Fetches the latest run_id for a workflow on a branch.
     */
    public long fetchLatestRunId(String owner, String repo, String workflowId, String branch) {
        try {
            String url = BASE + "/repos/" + owner + "/" + repo + "/actions/workflows/" + workflowId
                + "/runs?branch=" + branch + "&per_page=1";
            HttpRequest req = buildRequest("GET", url, null);
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            JsonNode root = mapper.readTree(res.body());
            JsonNode runs = root.get("workflow_runs");
            if (runs == null || runs.isEmpty()) throw new RuntimeException("No runs found for workflow");
            return runs.get(0).get("id").asLong();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("GitHub fetch runs error: " + e.getMessage(), e);
        }
    }

    /**
     * Fetches current status of a run. Returns a RunStatus record.
     */
    public RunStatus fetchRunStatus(String owner, String repo, long runId) {
        try {
            String url = BASE + "/repos/" + owner + "/" + repo + "/actions/runs/" + runId;
            HttpRequest req = buildRequest("GET", url, null);
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            JsonNode node = mapper.readTree(res.body());

            String status = node.path("status").asText();       // queued, in_progress, completed
            String conclusion = node.path("conclusion").asText(); // success, failure, cancelled, null
            String htmlUrl = node.path("html_url").asText();
            String headSha = node.path("head_sha").asText();
            String headMessage = node.path("head_commit").path("message").asText();
            String createdAt = node.path("created_at").asText();
            String updatedAt = node.path("updated_at").asText();

            PipelineStatus pipelineStatus = mapStatus(status, conclusion);
            return new RunStatus(pipelineStatus, htmlUrl, headSha, headMessage, createdAt, updatedAt);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("GitHub fetch run status error: " + e.getMessage(), e);
        }
    }

    /**
     * Cancels a running workflow run.
     */
    public void cancelRun(String owner, String repo, long runId) {
        try {
            String url = BASE + "/repos/" + owner + "/" + repo + "/actions/runs/" + runId + "/cancel";
            HttpRequest req = buildRequest("POST", url, "");
            http.send(req, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            throw new RuntimeException("GitHub cancel run error: " + e.getMessage(), e);
        }
    }

    public record Step(String name, PipelineStatus status, java.time.LocalDateTime startedAt,
                       java.time.LocalDateTime finishedAt) {}

    private java.time.LocalDateTime timestamp(String value) {
        return value == null || value.isBlank() ? null :
            java.time.LocalDateTime.ofInstant(java.time.Instant.parse(value), java.time.ZoneOffset.UTC);
    }

    public java.util.List<Step> fetchSteps(String owner, String repo, long runId) {
        try {
            String url = BASE + "/repos/" + owner + "/" + repo + "/actions/runs/" + runId + "/jobs?per_page=100";
            var response = http.send(buildRequest("GET", url, null), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IllegalStateException("GitHub jobs returned " + response.statusCode());
            var result = new java.util.ArrayList<Step>();
            for (JsonNode job : mapper.readTree(response.body()).path("jobs")) {
                for (JsonNode step : job.path("steps")) {
                    result.add(new Step(job.path("name").asText() + " / " + step.path("name").asText(),
                        mapStatus(step.path("status").asText(), step.path("conclusion").asText("")),
                        timestamp(step.path("started_at").asText(null)), timestamp(step.path("completed_at").asText(null))));
                }
            }
            return result;
        } catch (Exception e) {
            throw new IllegalStateException("Unable to fetch GitHub job steps", e);
        }
    }

    /**
     * Fetches jobs (steps) for a run — used for live log lines.
     */
    public String fetchRunLogs(String owner, String repo, long runId) {
        try {
            // Fetch jobs for this run
            String jobsUrl = BASE + "/repos/" + owner + "/" + repo + "/actions/runs/" + runId + "/jobs";
            HttpRequest req = buildRequest("GET", jobsUrl, null);
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            JsonNode root = mapper.readTree(res.body());
            JsonNode jobs = root.path("jobs");

            StringBuilder sb = new StringBuilder();
            sb.append("=== GitHub Actions Run #").append(runId).append(" ===\n\n");

            for (JsonNode job : jobs) {
                String jobName   = job.path("name").asText();
                String jobStatus = job.path("status").asText();
                String jobConc   = job.path("conclusion").asText("in_progress");
                sb.append("\u25b6 Job: ").append(jobName)
                  .append(" [").append(jobStatus).append("/").append(jobConc).append("]\n");

                for (JsonNode step : job.path("steps")) {
                    String stepName   = step.path("name").asText();
                    String stepStatus = step.path("status").asText();
                    String stepConc   = step.path("conclusion").asText("");
                    String started    = step.path("started_at").asText("");
                    String completed  = step.path("completed_at").asText("");

                    String icon = switch (stepConc) {
                        case "success"   -> "\u2714";
                        case "failure"   -> "\u2718";
                        case "skipped"   -> "\u25e6";
                        case "cancelled" -> "\u2298";
                        default -> stepStatus.equals("in_progress") ? "\u27f3" : "\u25cb";
                    };
                    sb.append("  ").append(icon).append(" ").append(stepName);
                    if (!started.isBlank())   sb.append("  started: ").append(started);
                    if (!completed.isBlank()) sb.append("  completed: ").append(completed);
                    sb.append("\n");
                }
                sb.append("\n");
            }

            if (jobs.isEmpty()) {
                sb.append("Run is queued — no jobs started yet. Refresh in a few seconds.\n");
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("GitHub fetch logs error: " + e.getMessage(), e);
        }
    }

    private PipelineStatus mapStatus(String status, String conclusion) {
        return switch (status) {
            case "queued" -> PipelineStatus.PENDING;
            case "in_progress" -> PipelineStatus.RUNNING;
            case "completed" -> switch (conclusion) {
                case "success" -> PipelineStatus.SUCCESS;
                case "cancelled", "skipped", "neutral" -> PipelineStatus.CANCELLED;
                default -> PipelineStatus.FAILED;
            };
            default -> PipelineStatus.PENDING;
        };
    }

    private HttpRequest buildRequest(String method, String url, String body) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("Content-Type", "application/json");

        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token);
        }

        if (body == null) {
            builder.GET();
        } else {
            builder.method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return builder.build();
    }

    public record RunStatus(
        PipelineStatus status,
        String htmlUrl,
        String headSha,
        String headMessage,
        String createdAt,
        String updatedAt
    ) {}
}
