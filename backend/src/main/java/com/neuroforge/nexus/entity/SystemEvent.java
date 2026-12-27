package com.neuroforge.nexus.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.time.LocalDateTime;

/** Domain event (what would be a Kafka message). Insert-only. */
@Entity
@Immutable
@Table(name = "system_event")
public class SystemEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String topic;

    @Column(nullable = false)
    private String type;

    /** INFO, WARN or CRITICAL. */
    @Column(nullable = false)
    private String severity;

    private String actor;

    @Column(columnDefinition = "TEXT")
    private String payload;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected SystemEvent() {}

    public SystemEvent(String topic, String type, String severity, String actor, String payload) {
        this.topic = topic;
        this.type = type;
        this.severity = severity;
        this.actor = actor;
        this.payload = payload;
    }

    public Long getId() { return id; }
    public String getTopic() { return topic; }
    public String getType() { return type; }
    public String getSeverity() { return severity; }
    public String getActor() { return actor; }
    public String getPayload() { return payload; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
