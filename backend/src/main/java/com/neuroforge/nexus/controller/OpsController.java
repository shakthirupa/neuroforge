package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.OpsDto;
import com.neuroforge.nexus.service.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/ops")
@PreAuthorize("isAuthenticated()")
public class OpsController {
    private final EventStreamService stream;
    private final KafkaStreamMonitor kafka;
    private final MonitoringService monitoring;
    private final SlotService slots;
    private final AlertService alerts;
    private final EventService events;
    private final AuditService audit;
    private final LogAnalysisService logs;
    private final IntegrationService integrations;
    public OpsController(MonitoringService monitoring, SlotService slots, AlertService alerts, EventService events,
                         AuditService audit, LogAnalysisService logs, IntegrationService integrations, EventStreamService stream, KafkaStreamMonitor kafka) {
        this.stream=stream; this.kafka=kafka;
        this.monitoring=monitoring; this.slots=slots; this.alerts=alerts; this.events=events;
        this.audit=audit; this.logs=logs; this.integrations=integrations;
    }
    @GetMapping("/health") public OpsDto.HealthSummary health() { return monitoring.health(); }
    @GetMapping("/resources") public OpsDto.ResourceSnapshot resources() { return monitoring.resources(); }
    @GetMapping("/slots") public List<OpsDto.SlotView> slots() { return slots.list().stream().map(OpsDto.SlotView::from).toList(); }
    @PostMapping("/slots/load") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public OpsDto.SlotView load(@RequestBody OpsDto.SlotLoadRequest req) {
        if (req.version()==null || !req.version().matches("[A-Za-z0-9][A-Za-z0-9._-]{0,39}"))
            throw new IllegalArgumentException("Invalid version");
        return OpsDto.SlotView.from(slots.loadStandby(req.version()));
    }
    @PostMapping("/slots/switch") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public OpsDto.SlotView switchSlot() { return OpsDto.SlotView.from(slots.switchTraffic("SLOT_PROMOTED")); }
    @PostMapping("/slots/{name}/health") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public OpsDto.SlotView slotHealth(@PathVariable String name, @RequestParam boolean healthy) {
        return OpsDto.SlotView.from(slots.setHealth(name, healthy));
    }
    @GetMapping("/alerts") public List<OpsDto.AlertView> alerts(@RequestParam(required=false) String status) {
        return alerts.list(status).stream().map(OpsDto.AlertView::from).toList();
    }
    @PostMapping("/alerts") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public OpsDto.AlertView createAlert(@RequestBody OpsDto.AlertRequest req) {
        return OpsDto.AlertView.from(alerts.createManual(req.severity(), req.title(), req.message()));
    }
    @PostMapping("/alerts/{id}/acknowledge") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public OpsDto.AlertView acknowledge(@PathVariable UUID id) { return OpsDto.AlertView.from(alerts.acknowledge(id)); }
    @PostMapping("/alerts/{id}/resolve") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public OpsDto.AlertView resolve(@PathVariable UUID id) { return OpsDto.AlertView.from(alerts.resolve(id)); }
    @GetMapping("/stream/status")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public KafkaStreamMonitor.Status streamStatus() { return kafka.status(); }
    @GetMapping(value="/stream", produces=org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public org.springframework.web.servlet.mvc.method.annotation.SseEmitter stream(@RequestParam(required=false) Long after) {
        return stream.connect(after);
    }
    @GetMapping("/events") public List<OpsDto.EventView> events(@RequestParam(defaultValue="100") int limit,
                                                               @RequestParam(required=false) String topic) {
        return events.recent(limit, topic).stream().map(OpsDto.EventView::from).toList();
    }
    @GetMapping("/audit") @PreAuthorize("hasRole('ADMIN')")
    public List<OpsDto.AuditView> audit(@RequestParam(defaultValue="100") int limit) {
        return audit.recent(limit).stream().map(OpsDto.AuditView::from).toList();
    }
    @GetMapping("/logs") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public List<OpsDto.LogRow> logs(@RequestParam(required=false) String type, @RequestParam(required=false) String level,
        @RequestParam(required=false) String actor, @RequestParam(required=false) String q,
        @RequestParam(defaultValue="100") int limit) { return logs.search(type, level, actor, q, limit); }
    @GetMapping("/integrations") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public OpsDto.IntegrationOverview integrations() { return integrations.overview(); }
    @PostMapping("/integrations/sonar") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public OpsDto.ToolStatus sonar(@RequestBody OpsDto.SonarSyncRequest req) { return integrations.syncSonar(req); }
    @PostMapping("/integrations/docker/rollback") @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public OpsDto.DockerRollbackResult docker(@RequestBody OpsDto.DockerRollbackRequest req) {
        return integrations.dockerRollback(req.version());
    }
    @PostMapping("/integrations/{source}") @PreAuthorize("permitAll()")
    public OpsDto.WebhookResult webhook(@PathVariable String source, @RequestHeader(value="X-Integration-Token",required=false) String token,
                                         @RequestBody OpsDto.WebhookRequest req) {
        if (!integrations.isValidToken(token)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid integration token");
        if (!List.of("github-actions","jenkins").contains(source)) throw new IllegalArgumentException("Unknown source");
        return integrations.handleWebhook(source, req);
    }
}


