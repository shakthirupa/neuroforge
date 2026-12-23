package com.neuroforge.nexus.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "role_audit_log")
public class RoleAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id", nullable = false)
    private UserProfile actor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_user_id", nullable = false)
    private UserProfile targetUser;

    @Column(name = "previous_role", nullable = false)
    @Enumerated(EnumType.STRING)
    private Role previousRole;

    @Column(name = "new_role", nullable = false)
    @Enumerated(EnumType.STRING)
    private Role newRole;

    @Column
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public UUID getId() { return id; }
    public UserProfile getActor() { return actor; }
    public void setActor(UserProfile actor) { this.actor = actor; }
    public UserProfile getTargetUser() { return targetUser; }
    public void setTargetUser(UserProfile targetUser) { this.targetUser = targetUser; }
    public Role getPreviousRole() { return previousRole; }
    public void setPreviousRole(Role previousRole) { this.previousRole = previousRole; }
    public Role getNewRole() { return newRole; }
    public void setNewRole(Role newRole) { this.newRole = newRole; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
