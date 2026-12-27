package com.neuroforge.nexus.service;

import com.neuroforge.nexus.config.CurrentUser;
import com.neuroforge.nexus.entity.AlertSeverity;
import com.neuroforge.nexus.entity.AlertStatus;
import com.neuroforge.nexus.entity.OpsAlert;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.OpsAlertRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class AlertService {

    private static final String TOPIC = "neuroforge.alert.v1";

    private final OpsAlertRepository repo;
    private final EventService events;
    private final AuditService audit;

    public AlertService(OpsAlertRepository repo, EventService events, AuditService audit) {
        this.repo = repo;
        this.events = events;
        this.audit = audit;
    }

    /** Raises an alert unless an unresolved one with the same source and title already exists. */
    @Transactional
    public OpsAlert raise(AlertSeverity severity, String source, String title, String message) {
        Optional<OpsAlert> existing = repo.findFirstBySourceAndTitleAndStatusNot(source, title, AlertStatus.RESOLVED);
        if (existing.isPresent()) return existing.get();

        OpsAlert a = new OpsAlert();
        a.setSeverity(severity);
        a.setSource(source);
        a.setTitle(title);
        a.setMessage(message);
        a = repo.save(a);
        events.publish(TOPIC, "ALERT_RAISED", severity.name(),
            Map.of("alertId", String.valueOf(a.getId()), "title", title, "source", source));
        return a;
    }

    /** Resolves a matching open alert automatically (for example when a service recovers). */
    @Transactional
    public void autoResolve(String source, String title) {
        repo.findFirstBySourceAndTitleAndStatusNot(source, title, AlertStatus.RESOLVED).ifPresent(a -> {
            a.setStatus(AlertStatus.RESOLVED);
            a.setResolvedBy("system");
            a.setResolvedAt(LocalDateTime.now());
            repo.save(a);
            events.publish(TOPIC, "ALERT_RESOLVED", "INFO",
                Map.of("alertId", String.valueOf(a.getId()), "title", title, "by", "system"));
        });
    }

    @Transactional(readOnly = true)
    public List<OpsAlert> list(String status) {
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ALL")) {
            return repo.findAllByOrderByCreatedAtDesc();
        }
        return repo.findByStatusOrderByCreatedAtDesc(AlertStatus.valueOf(status.toUpperCase()));
    }

    @Transactional
    public OpsAlert acknowledge(UUID id) {
        OpsAlert a = repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Alert not found"));
        if (a.getStatus() == AlertStatus.RESOLVED) throw new IllegalStateException("Alert is already resolved.");
        a.setStatus(AlertStatus.ACKNOWLEDGED);
        a.setAcknowledgedBy(CurrentUser.email());
        a.setAcknowledgedAt(LocalDateTime.now());
        a = repo.save(a);
        events.publish(TOPIC, "ALERT_ACKNOWLEDGED", "INFO", Map.of("alertId", String.valueOf(id)));
        audit.allowed("ALERT_ACKNOWLEDGED", "ALERT:" + id, a.getTitle());
        return a;
    }

    @Transactional
    public OpsAlert resolve(UUID id) {
        OpsAlert a = repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Alert not found"));
        a.setStatus(AlertStatus.RESOLVED);
        a.setResolvedBy(CurrentUser.email());
        a.setResolvedAt(LocalDateTime.now());
        a = repo.save(a);
        events.publish(TOPIC, "ALERT_RESOLVED", "INFO", Map.of("alertId", String.valueOf(id)));
        audit.allowed("ALERT_RESOLVED", "ALERT:" + id, a.getTitle());
        return a;
    }

    @Transactional
    public OpsAlert createManual(AlertSeverity severity, String title, String message) {
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Alert title is required.");
        OpsAlert a = raise(severity == null ? AlertSeverity.INFO : severity, "manual:" + CurrentUser.email(), title.trim(), message);
        audit.allowed("ALERT_CREATED", "ALERT:" + a.getId(), title);
        return a;
    }

    public long openCount() {
        return repo.countByStatusNot(AlertStatus.RESOLVED);
    }

    public long openCriticalCount() {
        return repo.countByStatusNotAndSeverity(AlertStatus.RESOLVED, AlertSeverity.CRITICAL);
    }
}
