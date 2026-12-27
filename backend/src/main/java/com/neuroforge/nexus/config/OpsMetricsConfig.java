package com.neuroforge.nexus.config;

import com.neuroforge.nexus.entity.AlertSeverity;
import com.neuroforge.nexus.entity.AlertStatus;
import com.neuroforge.nexus.repository.OpsAlertRepository;
import com.neuroforge.nexus.repository.ReleaseSlotRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Business gauges exposed at /actuator/prometheus for Grafana. */
@Configuration
public class OpsMetricsConfig {

    @Bean
    MeterBinder nexusOpsMetrics(OpsAlertRepository alerts, ReleaseSlotRepository slots) {
        return registry -> {
            Gauge.builder("nexus.alerts.open", alerts, r -> (double) r.countByStatusNot(AlertStatus.RESOLVED))
                .description("Unresolved alerts")
                .register(registry);
            Gauge.builder("nexus.alerts.critical", alerts,
                    r -> (double) r.countByStatusNotAndSeverity(AlertStatus.RESOLVED, AlertSeverity.CRITICAL))
                .description("Unresolved critical alerts")
                .register(registry);
            for (String slot : new String[]{"BLUE", "GREEN"}) {
                Gauge.builder("nexus.release.slot.traffic", slots,
                        r -> r.findById(slot).map(s -> (double) s.getTrafficPercent()).orElse(0.0))
                    .tag("slot", slot)
                    .description("Production traffic share per release slot")
                    .register(registry);
            }
        };
    }
}
