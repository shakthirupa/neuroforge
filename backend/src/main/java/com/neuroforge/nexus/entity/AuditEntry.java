package com.neuroforge.nexus.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;
import java.time.LocalDateTime;

/** Audit record. Insert-only: there is no setter and no update or delete API. */
@Entity
@Immutable
@Table(name = "audit_entry")
public class AuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private String actor;

    private String role;

    @Column(nullable = false)
    private String action;

    @Column(columnDefinition = "TEXT")
    private String resource;

    /** ALLOWED or DENIED. */
    @Column(nullable = false)
    private String outcome;

    @Column(columnDefinition = "TEXT")
    private String details;

    protected AuditEntry() {}

    public AuditEntry(String actor, String role, String action, String resource, String outcome, String details) {
        this.actor = actor;
        this.role = role;
        this.action = action;
        this.resource = resource;
        this.outcome = outcome;
        this.details = details;
    }

    public Long getId() { return id; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getActor() { return actor; }
    public String getRole() { return role; }
    public String getAction() { return action; }
    public String getResource() { return resource; }
    public String getOutcome() { return outcome; }
    public String getDetails() { return details; }
}
