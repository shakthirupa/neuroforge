package com.neuroforge.nexus.service;

import com.neuroforge.nexus.config.CurrentUser;
import com.neuroforge.nexus.entity.ReleaseSlot;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.ReleaseSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Blue/green release slots. One slot receives 100% of production traffic (ACTIVE),
 * the other holds the next or previous version (STANDBY, 0%).
 */
@Service
public class SlotService {

    public static final String BLUE = "BLUE";
    public static final String GREEN = "GREEN";
    private static final String TOPIC = "neuroforge.release.v1";

    private final ReleaseSlotRepository repo;
    private final EventService events;
    private final AuditService audit;
    private final org.springframework.beans.factory.ObjectProvider<KubernetesDeployer> kubernetes;

    public SlotService(ReleaseSlotRepository repo, EventService events, AuditService audit, org.springframework.beans.factory.ObjectProvider<KubernetesDeployer> kubernetes) {
        this.repo = repo;
        this.events = events;
        this.audit = audit; this.kubernetes = kubernetes;
    }

    @Transactional
    public void ensureSeeded() {
        if (!repo.existsById(BLUE)) repo.save(new ReleaseSlot(BLUE, "none", 100));
        if (!repo.existsById(GREEN)) repo.save(new ReleaseSlot(GREEN, "none", 0));
    }

    @Transactional(readOnly = true)
    public List<ReleaseSlot> list() {
        return repo.findAll().stream().sorted(Comparator.comparing(ReleaseSlot::getSlotName)).toList();
    }

    @Transactional(readOnly = true)
    public ReleaseSlot active() {
        List<ReleaseSlot> all = list();
        return all.stream().filter(s -> s.getTrafficPercent() > 0).findFirst()
            .orElseGet(() -> all.stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Release slots are not initialised.")));
    }

    @Transactional(readOnly = true)
    public ReleaseSlot standby() {
        ReleaseSlot act = active();
        return list().stream().filter(s -> !s.getSlotName().equals(act.getSlotName())).findFirst()
            .orElseThrow(() -> new IllegalStateException("Standby slot not found."));
    }

    /** Puts a version into the standby slot without sending it any traffic. */
    @Transactional
    public ReleaseSlot loadStandby(String version) {
        repo.lockAll();
        ReleaseSlot stb = standby();
        var kube=kubernetes.getIfAvailable();
        if(kube!=null) kube.prepare(stb.getSlotName(),version);
        stb.setVersion(version);
        stb.setHealth("HEALTHY");
        stb.setUpdatedBy(CurrentUser.email());
        stb.setUpdatedAt(LocalDateTime.now());
        stb = repo.save(stb);
        events.publish(TOPIC, "SLOT_LOADED", "INFO", Map.of("slot", stb.getSlotName(), "version", version));
        audit.allowed("SLOT_LOADED", "SLOT:" + stb.getSlotName(), "version " + version);
        return stb;
    }

    /** Switches 100% of traffic to the standby slot (promote, or roll back to the previous slot). */
    @Transactional
    public ReleaseSlot switchTraffic(String eventType) {
        repo.lockAll();
        ReleaseSlot act = active();
        ReleaseSlot stb = standby();
        if ("none".equals(stb.getVersion())) {
            throw new IllegalStateException("Standby slot " + stb.getSlotName() + " has no version loaded.");
        }
        if (!"HEALTHY".equals(stb.getHealth())) {
            throw new IllegalStateException("Standby slot " + stb.getSlotName() + " is UNHEALTHY; traffic was not switched.");
        }
        var kube=kubernetes.getIfAvailable();
        if(kube!=null) kube.switchTo(stb.getSlotName(),stb.getVersion());
        stb.setTrafficPercent(100);
        act.setTrafficPercent(0);
        String who = CurrentUser.email();
        LocalDateTime now = LocalDateTime.now();
        stb.setUpdatedBy(who);
        stb.setUpdatedAt(now);
        act.setUpdatedBy(who);
        act.setUpdatedAt(now);
        repo.save(act);
        stb = repo.save(stb);
        events.publish(TOPIC, eventType, "INFO",
            Map.of("from", act.getSlotName() + ":" + act.getVersion(), "to", stb.getSlotName() + ":" + stb.getVersion()));
        audit.allowed(eventType, "RELEASE_SLOT:" + stb.getSlotName() + ":" + stb.getVersion(),
            act.getSlotName() + " -> " + stb.getSlotName());
        return stb;
    }

    /** Makes sure the given version is the one receiving production traffic. */
    @Transactional
    public ReleaseSlot ensureActive(String version, String eventType) {
        repo.lockAll();
        ReleaseSlot act = active();
        if (act.getVersion().equals(version)) {
            if (!productionHealthy(version)) throw new IllegalStateException("Active production slot is unhealthy.");
            return act;
        }
        ReleaseSlot stb = standby();
        if (!stb.getVersion().equals(version)) loadStandby(version);
        return switchTraffic(eventType);
    }

    @Transactional(readOnly=true)
    public boolean productionHealthy(String version) {
        ReleaseSlot active=active();
        if (!java.util.Objects.equals(active.getVersion(),version) || !"HEALTHY".equals(active.getHealth())) return false;
        var kube=kubernetes.getIfAvailable();
        return kube==null || kube.activeHealthy(active.getSlotName(),version);
    }

    @Transactional
    public ReleaseSlot setHealth(String slotName, boolean healthy) {
        ReleaseSlot s = repo.findById(slotName.toUpperCase())
            .orElseThrow(() -> new ResourceNotFoundException("Slot not found: " + slotName));
        s.setHealth(healthy ? "HEALTHY" : "UNHEALTHY");
        s.setUpdatedBy(CurrentUser.email());
        s.setUpdatedAt(LocalDateTime.now());
        s = repo.save(s);
        events.publish(TOPIC, "SLOT_HEALTH_CHANGED", healthy ? "INFO" : "WARN",
            Map.of("slot", s.getSlotName(), "health", s.getHealth()));
        audit.allowed("SLOT_HEALTH_CHANGED", "SLOT:" + s.getSlotName(), s.getHealth());
        return s;
    }
}

