package com.neuroforge.nexus.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "pipeline")
public class Pipeline {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String repository;

    @Column(nullable = false)
    private String branch;

    @Column(name = "gh_owner")
    private String ghOwner;

    @Column(name = "gh_repo")
    private String ghRepo;

    @Column(name = "gh_workflow_id")
    private String ghWorkflowId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id")
    private Project project;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private PipelineStatus status = PipelineStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    void onUpdate() { this.updatedAt = LocalDateTime.now(); }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRepository() { return repository; }
    public void setRepository(String repository) { this.repository = repository; }
    public String getBranch() { return branch; }
    public void setBranch(String branch) { this.branch = branch; }
    public String getGhOwner() { return ghOwner; }
    public void setGhOwner(String ghOwner) { this.ghOwner = ghOwner; }
    public String getGhRepo() { return ghRepo; }
    public void setGhRepo(String ghRepo) { this.ghRepo = ghRepo; }
    public String getGhWorkflowId() { return ghWorkflowId; }
    public void setGhWorkflowId(String ghWorkflowId) { this.ghWorkflowId = ghWorkflowId; }
    public Project getProject() { return project; }
    public void setProject(Project project) { this.project = project; }
    public PipelineStatus getStatus() { return status; }
    public void setStatus(PipelineStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
