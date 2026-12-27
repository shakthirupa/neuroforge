package com.neuroforge.nexus.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** One side of the blue/green production setup (slot names: BLUE, GREEN). */
@Entity
@Table(name = "release_slot")
public class ReleaseSlot {

    @Id
    @Column(name = "slot_name", length = 10)
    private String slotName;

    @Column(nullable = false)
    private String version = "none";

    @Column(name = "traffic_percent", nullable = false)
    private int trafficPercent;

    /** HEALTHY or UNHEALTHY. */
    @Column(nullable = false)
    private String health = "HEALTHY";

    @Column(name = "updated_by")
    private String updatedBy;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected ReleaseSlot() {}

    public ReleaseSlot(String slotName, String version, int trafficPercent) {
        this.slotName = slotName;
        this.version = version;
        this.trafficPercent = trafficPercent;
    }

    public String getSlotName() { return slotName; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public int getTrafficPercent() { return trafficPercent; }
    public void setTrafficPercent(int trafficPercent) { this.trafficPercent = trafficPercent; }
    public String getHealth() { return health; }
    public void setHealth(String health) { this.health = health; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
