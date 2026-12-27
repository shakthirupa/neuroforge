package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.OpsDto;
import com.neuroforge.nexus.entity.ReleaseSlot;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.RuntimeMXBean;
import java.lang.management.ThreadMXBean;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Service health and live JVM / OS resource metrics. */
@Service
public class MonitoringService {

    private static final long MB = 1024L * 1024L;

    private final DbProbe db;
    private final SlotService slots;
    private final AlertService alerts;
    private final EventService events;
    private final IntegrationService integrations;
    private final EventStreamService stream;
    private final KafkaStreamMonitor kafka;

    public MonitoringService(DbProbe db, SlotService slots, AlertService alerts,
                             EventService events, IntegrationService integrations, EventStreamService stream, KafkaStreamMonitor kafka) {
        this.db = db;
        this.slots = slots;
        this.alerts = alerts;
        this.events = events;
        this.integrations = integrations;
        this.stream = stream;
        this.kafka = kafka;
    }

    public OpsDto.HealthSummary health() {
        DbProbe.Ping ping = db.ping();
        long uptime = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
        if (!ping.up()) return new OpsDto.HealthSummary("DOWN", uptime, "DEGRADED", "DOWN", ping.latencyMs(),
            "UNAVAILABLE", 0, 0, 0, List.of(), List.of(
                new OpsDto.ComponentStatus("PostgreSQL JDBC", "DOWN", String.valueOf(ping.error()))), LocalDateTime.now());
        long open = alerts.openCount();
        long critical = alerts.openCriticalCount();
        List<ReleaseSlot> slotList = slots.list();
        ReleaseSlot active = slots.active();
        boolean activeHealthy = "HEALTHY".equals(active.getHealth());

        String api;
        if (!ping.up()) api = "DOWN";
        else if (critical > 0 || !activeHealthy) api = "DEGRADED";
        else api = "UP";

        List<OpsDto.ComponentStatus> matrix = new ArrayList<>();
        matrix.add(new OpsDto.ComponentStatus("HTTP API", api,
            "Prometheus scrape endpoint: GET /actuator/prometheus"));
        matrix.add(new OpsDto.ComponentStatus("PostgreSQL JDBC", ping.up() ? "CONNECTED" : "DOWN",
            ping.up() ? "Round-trip ping: " + ping.latencyMs() + " ms" : String.valueOf(ping.error())));
        matrix.add(new OpsDto.ComponentStatus("Event Streaming", "CONNECTED",
            events.mode() + " | " + stream.connectedCount() + " SSE subscribers | " + events.total() + " events stored"));
        var kafkaState = kafka.status();
        matrix.add(new OpsDto.ComponentStatus("Kafka", kafkaState.kafkaStatus(), "Received: " + kafkaState.received() + " | Outbox pending: " + kafkaState.pendingOutbox()));
        for (OpsDto.ToolStatus t : integrations.probeForMatrix()) {
            matrix.add(new OpsDto.ComponentStatus(t.tool(), t.status(), t.details().getOrDefault("summary", "")));
        }

        return new OpsDto.HealthSummary(api, uptime, api, ping.up() ? "UP" : "DOWN", ping.latencyMs(),
            events.mode(), events.total(), open, critical,
            slotList.stream().map(OpsDto.SlotView::from).toList(), matrix, LocalDateTime.now());
    }

    public OpsDto.ResourceSnapshot resources() {
        MemoryMXBean mem = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        RuntimeMXBean rt = ManagementFactory.getRuntimeMXBean();
        DbProbe.Ping ping = db.ping();

        double processCpu = 0;
        double systemCpu = 0;
        long osTotal = 0;
        long osFree = 0;
        java.lang.management.OperatingSystemMXBean base = ManagementFactory.getOperatingSystemMXBean();
        if (base instanceof com.sun.management.OperatingSystemMXBean os) {
            processCpu = clampPercent(os.getProcessCpuLoad());
            systemCpu = clampPercent(os.getCpuLoad());
            osTotal = os.getTotalMemorySize() / MB;
            osFree = os.getFreeMemorySize() / MB;
        }
        long heapUsed = mem.getHeapMemoryUsage().getUsed() / MB;
        long heapMax = mem.getHeapMemoryUsage().getMax() / MB;
        long heapCommitted = mem.getHeapMemoryUsage().getCommitted() / MB;
        long nonHeap = mem.getNonHeapMemoryUsage().getUsed() / MB;
        double heapPct = heapMax > 0 ? round1(heapUsed * 100.0 / heapMax) : 0;
        double osPct = osTotal > 0 ? round1((osTotal - osFree) * 100.0 / osTotal) : 0;

        ReleaseSlot active = slots.active();
        ReleaseSlot standby = slots.standby();

        List<OpsDto.Metric> telemetry = new ArrayList<>();
        telemetry.add(new OpsDto.Metric("jvm.uptime.seconds", rt.getUptime() / 1000 + "s", "JVM runtime uptime"));
        telemetry.add(new OpsDto.Metric("os.cpu.processors", String.valueOf(Runtime.getRuntime().availableProcessors()),
            "Logical CPU cores available to JVM"));
        telemetry.add(new OpsDto.Metric("release.active_slot", active.getSlotName() + " (" + active.getVersion() + ")",
            "Standby: " + standby.getSlotName() + " (" + standby.getVersion() + ")"));
        telemetry.add(new OpsDto.Metric("events.stored", String.valueOf(events.total()), "Stream mode: " + events.mode()));
        telemetry.add(new OpsDto.Metric("sse.subscribers", String.valueOf(stream.connectedCount()), "Active SSE connections on this instance"));
        telemetry.add(new OpsDto.Metric("alerts.open", String.valueOf(alerts.openCount()),
            "Critical open alerts: " + alerts.openCriticalCount()));

        return new OpsDto.ResourceSnapshot(LocalDateTime.now(), "/actuator/prometheus", true,
            processCpu, systemCpu, heapUsed, heapMax, heapCommitted, nonHeap, heapPct,
            threads.getThreadCount(), threads.getPeakThreadCount(), Runtime.getRuntime().availableProcessors(),
            ping.up(), ping.latencyMs(), osTotal, osFree, osPct, telemetry);
    }

    private static double clampPercent(double load) {
        if (load < 0) return 0;
        return round1(load * 100.0);
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}

