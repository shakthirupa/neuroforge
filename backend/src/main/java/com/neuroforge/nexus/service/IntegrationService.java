package com.neuroforge.nexus.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuroforge.nexus.dto.OpsDto;
import com.neuroforge.nexus.entity.AlertSeverity;
import com.neuroforge.nexus.entity.DeploymentEnvironment;
import com.neuroforge.nexus.entity.RollbackRecord;
import com.neuroforge.nexus.repository.RollbackRecordRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Status of the DevOps toolchain (Git, Docker, CI servers, SonarQube, PostgreSQL) and CI webhooks. */
@Service
public class IntegrationService {

    private static final Pattern JDBC = Pattern.compile("jdbc:postgresql://([^:/]+)(?::(\\d+))?/([^?]+).*");
    private static final Pattern SAFE_VERSION = Pattern.compile("^[A-Za-z0-9._-]{1,40}$");
    private static final String TOPIC = "neuroforge.cicd.v1";

    @Value("${app.repo-root:..}")
    private String repoRoot;
    @Value("${app.integration.token:}")
    private String integrationToken;
    @Value("${github.token:}") private String githubToken;
    @Value("${github.repo:}") private String githubRepo;
    @Value("${app.jenkins.url:}") private String jenkinsUrl;
    @Value("${app.jenkins.job:}") private String jenkinsJob;
    @Value("${app.jenkins.user:}") private String jenkinsUser;
    @Value("${app.jenkins.token:}") private String jenkinsToken;
    @Value("${app.require-quality-gate:false}") private boolean requireQualityGate;
    private volatile long sonarCheckedAt;
    @Value("${sonar.url:}")
    private String sonarUrl;
    @Value("${sonar.token:}")
    private String sonarToken;
    @Value("${sonar.project-key:neuroforge-nexus}")
    private String sonarProjectKey;
    @Value("${app.docker.rollback-command:}")
    private String dockerRollbackCommand;

    private final DbProbe db;
    private final EventService events;
    private final AuditService audit;
    private final AlertService alerts;
    private final PipelineService pipelines;
    private final RollbackRecordRepository rollbackRepo;

    private final Map<String, LocalDateTime> lastSynced = new ConcurrentHashMap<>();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private volatile String sonarGate = "NOT_RUN";
    private volatile Double sonarCoverage = null;

    public IntegrationService(DbProbe db, EventService events, AuditService audit, AlertService alerts,
                              PipelineService pipelines, RollbackRecordRepository rollbackRepo) {
        this.db = db;
        this.events = events;
        this.audit = audit;
        this.alerts = alerts;
        this.pipelines = pipelines;
        this.rollbackRepo = rollbackRepo;
    }

    // ── Status ───────────────────────────────────────────────────────────────

    public OpsDto.IntegrationOverview overview() {
        List<OpsDto.ToolStatus> tools = List.of(git(), docker(), githubActions(), jenkins(), sonar(), postgres());
        return new OpsDto.IntegrationOverview(!integrationToken.isBlank(), tools, LocalDateTime.now());
    }

    /** Docker and SonarQube rows for the service-health readiness matrix. */
    public List<OpsDto.ToolStatus> probeForMatrix() {
        return List.of(docker(), sonar());
    }

    private OpsDto.ToolStatus git() {
        File root = new File(repoRoot);
        Map<String, String> d = new LinkedHashMap<>();
        String version = ShellProbe.run(4, root, "git", "--version");
        if (version == null) {
            d.put("summary", "git CLI not found on the backend host");
            return new OpsDto.ToolStatus("git", "Git (Local Repository)", "NOT_FOUND", d);
        }
        d.put("cli", version);
        String branch = ShellProbe.run(4, root, "git", "rev-parse", "--abbrev-ref", "HEAD");
        String commit = ShellProbe.run(4, root, "git", "log", "-1", "--pretty=%h %s");
        String origin = ShellProbe.run(4, root, "git", "config", "--get", "remote.origin.url");
        if (branch == null) {
            d.put("summary", "Not a git repository: " + root.getAbsolutePath());
            return new OpsDto.ToolStatus("git", "Git (Local Repository)", "NOT_A_REPOSITORY", d);
        }
        d.put("branch", branch);
        d.put("latestCommit", commit != null ? commit : "n/a");
        d.put("remoteOrigin", origin != null ? origin.replaceAll("//[^/@]+@", "//***@") : "none");
        d.put("summary", branch + " @ " + (commit != null ? commit : "n/a"));
        return new OpsDto.ToolStatus("git", "Git (Local Repository)", "CONNECTED", d);
    }

    private OpsDto.ToolStatus docker() {
        Map<String, String> d = new LinkedHashMap<>();
        String client = ShellProbe.run(5, "docker", "version", "--format", "{{.Client.Version}}");
        if (client == null) {
            d.put("summary", "docker CLI not found on the backend host");
            return new OpsDto.ToolStatus("docker", "Docker Engine", "NOT_FOUND", d);
        }
        String server = ShellProbe.run(6, "docker", "version", "--format", "{{.Server.Version}}");
        d.put("client", client);
        if (server == null) {
            d.put("summary", "Docker CLI " + client + " found but the engine is not reachable");
            return new OpsDto.ToolStatus("docker", "Docker Engine", "OFFLINE", d);
        }
        String ps = ShellProbe.run(6, "docker", "ps", "--format", "{{.Names}} ({{.Status}})");
        d.put("server", server);
        d.put("containers", ps == null || ps.isBlank() ? "none running" : ps.replace("\n", "; ").replace("\r", ""));
        d.put("summary", server);
        return new OpsDto.ToolStatus("docker", "Docker Engine", "ONLINE", d);
    }

    private OpsDto.ToolStatus githubActions() {
        Map<String,String> d=new LinkedHashMap<>();
        d.put("webhook","/api/ops/integrations/github-actions");
        d.put("lastSynced",formatSynced("github-actions"));
        if (githubToken.isBlank() || !githubRepo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) {
            d.put("summary","Configure GITHUB_TOKEN and GITHUB_REPO to check live runs");
            return new OpsDto.ToolStatus("github-actions","GitHub Actions","NOT_CONFIGURED",d);
        }
        try {
            var req=HttpRequest.newBuilder(URI.create("https://api.github.com/repos/"+githubRepo+"/actions/runs?per_page=1"))
                .timeout(Duration.ofSeconds(8)).header("Authorization","Bearer "+githubToken)
                .header("Accept","application/vnd.github+json").GET().build();
            var res=http.send(req,HttpResponse.BodyHandlers.ofString());
            if(res.statusCode()!=200) throw new IllegalStateException();
            var run=mapper.readTree(res.body()).path("workflow_runs").path(0);
            d.put("summary","GitHub API connected");
            if(!run.isMissingNode()) {
                d.put("run",run.path("id").asText());
                d.put("status",run.path("status").asText());
                d.put("conclusion",run.path("conclusion").asText("pending"));
            }
            return new OpsDto.ToolStatus("github-actions","GitHub Actions","CONNECTED",d);
        } catch(Exception e) {
            if(e instanceof InterruptedException) Thread.currentThread().interrupt();
            d.put("summary","GitHub API unavailable or credentials rejected");
            return new OpsDto.ToolStatus("github-actions","GitHub Actions","OFFLINE",d);
        }
    }

    private OpsDto.ToolStatus jenkins() {
        Map<String,String> d=new LinkedHashMap<>();
        d.put("webhook","/api/ops/integrations/jenkins");
        d.put("lastSynced",formatSynced("jenkins"));
        if(jenkinsUrl.isBlank()) {
            d.put("summary","Configure JENKINS_URL to check the live server");
            return new OpsDto.ToolStatus("jenkins","Jenkins CI/CD","NOT_CONFIGURED",d);
        }
        try {
            String base=jenkinsUrl.replaceAll("/+$","");
            URI uri=URI.create(base);
            if(!List.of("http","https").contains(uri.getScheme()) || uri.getUserInfo()!=null) throw new IllegalArgumentException();
            String path="";
            if(!jenkinsJob.isBlank()) {
                for(String part:jenkinsJob.split("/")) {
                    if(!part.matches("[A-Za-z0-9_. -]+")) throw new IllegalArgumentException();
                    path+="/job/"+java.net.URLEncoder.encode(part,StandardCharsets.UTF_8).replace("+","%20");
                }
            }
            var builder=HttpRequest.newBuilder(URI.create(base+path+"/api/json")).timeout(Duration.ofSeconds(8)).GET();
            if(!jenkinsUser.isBlank() && !jenkinsToken.isBlank())
                builder.header("Authorization","Basic "+Base64.getEncoder().encodeToString(
                    (jenkinsUser+":"+jenkinsToken).getBytes(StandardCharsets.UTF_8)));
            var res=http.send(builder.build(),HttpResponse.BodyHandlers.ofString());
            if(res.statusCode()!=200) throw new IllegalStateException();
            var json=mapper.readTree(res.body());
            d.put("summary","Jenkins API connected");
            d.put("name",json.path("displayName").asText(json.path("name").asText("Jenkins")));
            if(!jenkinsJob.isBlank()) d.put("lastBuild",json.path("lastBuild").path("number").asText("unknown"));
            return new OpsDto.ToolStatus("jenkins","Jenkins CI/CD","CONNECTED",d);
        } catch(Exception e) {
            if(e instanceof InterruptedException) Thread.currentThread().interrupt();
            d.put("summary","Jenkins API unavailable or credentials rejected");
            return new OpsDto.ToolStatus("jenkins","Jenkins CI/CD","OFFLINE",d);
        }
    }

    private synchronized OpsDto.ToolStatus sonar() {
        Map<String,String> d=new LinkedHashMap<>();
        boolean live=!sonarUrl.isBlank();
        if(live && System.currentTimeMillis()-sonarCheckedAt>30000) {
            try {
                String[] result=fetchSonar();
                sonarGate=result[0];
                sonarCoverage=result[1]==null?null:Double.valueOf(result[1]);
                lastSynced.put("sonar",LocalDateTime.now());
            } catch(Exception e) {
                if(e instanceof InterruptedException) Thread.currentThread().interrupt();
                sonarGate="UNAVAILABLE";
            }
            sonarCheckedAt=System.currentTimeMillis();
        }
        d.put("mode",live?"API_SYNC":"NOT_CONFIGURED");
        d.put("qualityGate",sonarGate);
        d.put("coverage",sonarCoverage==null?"unknown":sonarCoverage+"%");
        d.put("lastSynced",formatSynced("sonar"));
        d.put("summary","Quality gate "+sonarGate);
        return new OpsDto.ToolStatus("sonarqube","SonarQube Quality Gate",live?sonarGate:"NOT_CONFIGURED",d);
    }

    private OpsDto.ToolStatus postgres() {
        Map<String, String> d = new LinkedHashMap<>();
        DbProbe.Ping ping = db.ping();
        String url = db.jdbcUrl();
        Matcher m = url == null ? null : JDBC.matcher(url);
        if (m != null && m.matches()) {
            d.put("host", m.group(1));
            d.put("port", m.group(2) != null ? m.group(2) : "5432");
            d.put("database", m.group(3));
        } else if (url != null) {
            d.put("url", url);
        }
        d.put("latency", ping.latencyMs() + " ms");
        d.put("summary", ping.up() ? "Round-trip " + ping.latencyMs() + " ms" : String.valueOf(ping.error()));
        return new OpsDto.ToolStatus("postgresql", "PostgreSQL Database", ping.up() ? "CONNECTED" : "DOWN", d);
    }

    private String formatSynced(String key) {
        LocalDateTime t = lastSynced.get(key);
        return t == null ? "Not synced yet" : t.toString();
    }

    // ── Webhooks ─────────────────────────────────────────────────────────────

    public boolean isValidToken(String header) {
        if (integrationToken.isBlank() || header == null) return false;
        return MessageDigest.isEqual(integrationToken.getBytes(StandardCharsets.UTF_8),
            header.getBytes(StandardCharsets.UTF_8));
    }

    /** Handles a build notification (or manual trigger) from GitHub Actions or Jenkins. */
    public OpsDto.WebhookResult handleWebhook(String source, OpsDto.WebhookRequest req) {
        String branch = req.branch() == null || req.branch().isBlank() ? "main" : req.branch().trim();
        String version = req.version() == null || req.version().isBlank() ? "unversioned" : req.version().trim();

        String gate;
        if (requireQualityGate) sonar();
        if (requireQualityGate && (sonarUrl.isBlank() || !"PASSED".equals(sonarGate))) gate = "FAILED";
        else if (Boolean.TRUE.equals(req.simulateSonarFailure())) gate = "FAILED";
        else if ("FAILED".equals(sonarGate) || "UNAVAILABLE".equals(sonarGate)) gate = "FAILED";
        else gate = "NOT_RUN".equals(sonarGate) ? "NOT_RUN" : "PASSED";

        String status;
        String message;
        boolean buildFailed = req.status() != null && List.of("failure", "failed", "cancelled").contains(req.status().toLowerCase(Locale.ROOT));
        if ("jenkins".equals(source) && req.pipelineId()!=null && req.buildNumber()!=null)
            pipelines.recordJenkinsRun(req.pipelineId(),req.buildNumber(),
                ("FAILED".equals(gate) || buildFailed)?"failure":req.status(),req.durationSeconds(),req.version());
        if ("FAILED".equals(gate) || buildFailed) {
            status = "FAILED";
            message = "Build or quality gate failed; release " + version + " is blocked.";
            alerts.raise(AlertSeverity.CRITICAL, source, "Build or quality gate failed: " + version + " (" + branch + ")", message);
            if (req.ghRunId() != null && req.status() != null && !req.status().isBlank())
                pipelines.recordExternalRun(req.pipelineId(), req.ghRunId(), ("FAILED".equals(gate) || buildFailed) ? "failure" : req.status(), req.commitSha(), req.commitMessage(), req.version());
            events.publish(TOPIC, "BUILD_BLOCKED_QUALITY_GATE", "CRITICAL",
                Map.of("source", source, "branch", branch, "version", version));
        } else {
            status = "SUCCESS";
            message = "Build accepted for " + version + " on " + branch
                + ("NOT_RUN".equals(gate) ? " (quality gate not run)." : ".");
            if (req.ghRunId() != null && req.status() != null && !req.status().isBlank()) {
                pipelines.recordExternalRun(req.pipelineId(), req.ghRunId(), ("FAILED".equals(gate) || buildFailed) ? "failure" : req.status(), req.commitSha(), req.commitMessage(), req.version());
            }
            events.publish(TOPIC, "BUILD_ACCEPTED", "INFO",
                Map.of("source", source, "branch", branch, "version", version));
        }
        lastSynced.put(source, LocalDateTime.now());
        audit.allowed("CI_WEBHOOK_" + source.toUpperCase(Locale.ROOT).replace('-', '_'),
            "BRANCH:" + branch + " VERSION:" + version, status + " / gate " + gate);
        return new OpsDto.WebhookResult(source, branch, version, status, gate, message, LocalDateTime.now());
    }

    // ── SonarQube ────────────────────────────────────────────────────────────

    public OpsDto.ToolStatus syncSonar(OpsDto.SonarSyncRequest req) {
        if (sonarUrl.isBlank()) throw new IllegalStateException("Configure SonarQube before syncing.");
        String status;
        Double coverage;
        try {
            String[] live = fetchSonar();
            status = live[0];
            coverage = live[1] == null ? null : Double.valueOf(live[1]);
            sonarCheckedAt = System.currentTimeMillis();
        } catch (Exception e) {
            sonarGate = "UNAVAILABLE";
            sonarCheckedAt = System.currentTimeMillis();
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("SonarQube quality gate could not be verified", e);
        }
        sonarGate = status;
        sonarCoverage = coverage;
        lastSynced.put("sonar", LocalDateTime.now());
        if ("FAILED".equals(status)) {
            alerts.raise(AlertSeverity.CRITICAL, "sonarqube", "SonarQube quality gate FAILED",
                "Coverage: " + (coverage == null ? "unknown" : coverage + "%"));
        } else {
            alerts.autoResolve("sonarqube", "SonarQube quality gate FAILED");
        }
        events.publish(TOPIC, "SONAR_SYNCED", "FAILED".equals(status) ? "WARN" : "INFO",
            Map.of("gate", status, "coverage", String.valueOf(coverage)));
        audit.allowed("SONAR_SYNC", "SONARQUBE", status);
        return sonar();
    }

    private String[] fetchSonar() throws Exception {
        String auth = "Basic " + Base64.getEncoder().encodeToString((sonarToken + ":").getBytes(StandardCharsets.UTF_8));
        String base = sonarUrl.endsWith("/") ? sonarUrl.substring(0, sonarUrl.length() - 1) : sonarUrl;
        HttpRequest gateReq = HttpRequest.newBuilder(URI.create(base + "/api/qualitygates/project_status?projectKey=" + sonarProjectKey))
            .header("Authorization", auth).timeout(Duration.ofSeconds(8)).GET().build();
        HttpResponse<String> gateRes = http.send(gateReq, HttpResponse.BodyHandlers.ofString());
        if (gateRes.statusCode() != 200) throw new IllegalStateException("SonarQube returned " + gateRes.statusCode());
        String gate = "OK".equalsIgnoreCase(mapper.readTree(gateRes.body()).path("projectStatus").path("status").asText())
            ? "PASSED" : "FAILED";

        String coverage = null;
        HttpRequest covReq = HttpRequest.newBuilder(URI.create(base + "/api/measures/component?component=" + sonarProjectKey + "&metricKeys=coverage"))
            .header("Authorization", auth).timeout(Duration.ofSeconds(8)).GET().build();
        HttpResponse<String> covRes = http.send(covReq, HttpResponse.BodyHandlers.ofString());
        if (covRes.statusCode() == 200) {
            JsonNode measures = mapper.readTree(covRes.body()).path("component").path("measures");
            if (measures.isArray() && !measures.isEmpty()) coverage = measures.get(0).path("value").asText(null);
        }
        return new String[]{gate, coverage};
    }

    // ── Docker rollback ──────────────────────────────────────────────────────

    /**
     * Records a container rollback and, when app.docker.rollback-command is configured,
     * runs it with {version} replaced by the (validated) version tag. Otherwise it is a dry run.
     */
    public OpsDto.DockerRollbackResult dockerRollback(String version) {
        if (version == null || !SAFE_VERSION.matcher(version).matches()) {
            throw new IllegalArgumentException("Version must be 1-40 characters of letters, digits, '.', '_' or '-'.");
        }
        String server = ShellProbe.run(6, "docker", "version", "--format", "{{.Server.Version}}");
        if (server == null) throw new IllegalStateException("Docker engine is not reachable from the backend host.");

        boolean executed = false;
        String message;
        if (dockerRollbackCommand.isBlank()) {
            message = "Dry run: Docker " + server + " is reachable. Set app.docker.rollback-command to run a real rollback.";
        } else {
            String cmd = dockerRollbackCommand.replace("{version}", version);
            boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
            String[] shell = windows ? new String[]{"cmd", "/c", cmd} : new String[]{"sh", "-c", cmd};
            String out = ShellProbe.run(120, new File(repoRoot), shell);
            executed = out != null;
            message = executed ? "Rollback command completed for " + version + "."
                               : "Rollback command failed or timed out for " + version + ".";
            if (!executed) {
                alerts.raise(AlertSeverity.CRITICAL, "docker", "Docker rollback failed: " + version, message);
            }
        }

        RollbackRecord rec = new RollbackRecord();
        rec.setKind("DOCKER");
        rec.setToVersion(version);
        rec.setEnvironment(DeploymentEnvironment.PROD);
        rec.setReason(message);
        rec.setTriggeredBy(com.neuroforge.nexus.config.CurrentUser.email());
        rec = rollbackRepo.save(rec);
        events.publish("neuroforge.release.v1", "DOCKER_ROLLBACK", executed ? "INFO" : "WARN",
            Map.of("version", version, "executed", String.valueOf(executed)));
        audit.allowed("DOCKER_ROLLBACK", "IMAGE:" + version, message);
        return new OpsDto.DockerRollbackResult(version, executed, message, rec.getId());
    }
}




