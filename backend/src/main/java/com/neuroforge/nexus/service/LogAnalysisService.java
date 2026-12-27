package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.OpsDto;
import com.neuroforge.nexus.entity.AuditEntry;
import com.neuroforge.nexus.entity.SystemEvent;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Unified view over domain events and audit entries. */
@Service
public class LogAnalysisService {

    private final EventService events;
    private final AuditService audit;

    public LogAnalysisService(EventService events, AuditService audit) {
        this.events = events;
        this.audit = audit;
    }

    public List<OpsDto.LogRow> search(String type, String level, String actor, String q, int limit) {
        List<OpsDto.LogRow> rows = new ArrayList<>();
        boolean wantEvents = type == null || type.isBlank() || type.equalsIgnoreCase("ALL") || type.equalsIgnoreCase("EVENT");
        boolean wantAudit = type == null || type.isBlank() || type.equalsIgnoreCase("ALL") || type.equalsIgnoreCase("AUDIT");

        if (wantEvents) {
            for (SystemEvent e : events.recent(500, null)) {
                rows.add(new OpsDto.LogRow("EVENT", e.getId(), "EVT-" + e.getId(), e.getCreatedAt(),
                    e.getSeverity().equals("INFO") ? "INFO" : e.getSeverity().equals("CRITICAL") ? "CRITICAL" : "WARN",
                    e.getTopic() + " / " + e.getType(), String.valueOf(e.getPayload()), e.getActor(), "-"));
            }
        }
        if (wantAudit) {
            for (AuditEntry a : audit.recent(500)) {
                rows.add(new OpsDto.LogRow("AUDIT", a.getId(), "AUD-" + a.getId(), a.getCreatedAt(),
                    "DENIED".equals(a.getOutcome()) ? "WARN" : "INFO",
                    a.getRole() + " / " + a.getAction(),
                    (a.getResource() == null ? "" : a.getResource()) + (a.getDetails() == null ? "" : " | " + a.getDetails()),
                    a.getActor(), a.getOutcome()));
            }
        }

        String lvl = level == null ? "" : level.trim().toUpperCase(Locale.ROOT);
        String act = actor == null ? "" : actor.trim().toLowerCase(Locale.ROOT);
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);

        return rows.stream()
            .filter(r -> lvl.isEmpty() || lvl.equals("ALL") || r.level().equals(lvl))
            .filter(r -> act.isEmpty() || (r.actor() != null && r.actor().toLowerCase(Locale.ROOT).contains(act)))
            .filter(r -> query.isEmpty()
                || r.category().toLowerCase(Locale.ROOT).contains(query)
                || r.detail().toLowerCase(Locale.ROOT).contains(query))
            .sorted(Comparator.comparing(OpsDto.LogRow::timestamp).reversed())
            .limit(Math.max(1, Math.min(limit, 500)))
            .toList();
    }
}
