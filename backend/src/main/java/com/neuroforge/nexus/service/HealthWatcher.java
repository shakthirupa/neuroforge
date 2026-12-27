package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.OpsDto;
import com.neuroforge.nexus.entity.AlertSeverity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Periodically checks the platform and raises or clears alerts. */
@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="app.jobs.ops",havingValue="true",matchIfMissing=true)
public class HealthWatcher {

    private static final String SOURCE = "health-watcher";

    private final DbProbe db;
    private final AlertService alerts;
    private final MonitoringService monitoring;

    public HealthWatcher(DbProbe db, AlertService alerts, @Lazy MonitoringService monitoring) {
        this.db = db;
        this.alerts = alerts;
        this.monitoring = monitoring;
    }

    @Scheduled(initialDelayString = "${ops.watch.initial-delay-ms:30000}",
               fixedDelayString = "${ops.watch.interval-ms:60000}")
    public void check() {
        DbProbe.Ping ping = db.ping();
        if (!ping.up()) {
            alerts.raise(AlertSeverity.CRITICAL, SOURCE, "Database unreachable", String.valueOf(ping.error()));
            return;
        }
        alerts.autoResolve(SOURCE, "Database unreachable");

        OpsDto.ResourceSnapshot r = monitoring.resources();
        if (r.heapPercent() > 85) {
            alerts.raise(AlertSeverity.WARN, SOURCE, "High JVM heap usage",
                "Heap at " + r.heapPercent() + "% (" + r.heapUsedMb() + " / " + r.heapMaxMb() + " MB)");
        } else {
            alerts.autoResolve(SOURCE, "High JVM heap usage");
        }
        if (r.processCpuPercent() > 90) {
            alerts.raise(AlertSeverity.WARN, SOURCE, "High process CPU", "Process CPU at " + r.processCpuPercent() + "%");
        } else {
            alerts.autoResolve(SOURCE, "High process CPU");
        }
    }
}
