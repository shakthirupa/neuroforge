package com.neuroforge.nexus.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name="project_requirement")
public class Requirement {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) private Project project;
    @Column(nullable=false) private String title;
    @Column(columnDefinition="TEXT") private String description;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Priority priority = Priority.MEDIUM;
    @Column(nullable=false) private String status = "DRAFT";
    @Column(updatable=false, nullable=false) private LocalDateTime createdAt = LocalDateTime.now();
    public UUID getId(){return id;}
    public Project getProject(){return project;}
    public void setProject(Project p){project=p;}
    public String getTitle(){return title;}
    public void setTitle(String v){title=v;}
    public String getDescription(){return description;}
    public void setDescription(String v){description=v;}
    public Priority getPriority(){return priority;}
    public void setPriority(Priority v){priority=v;}
    public String getStatus(){return status;}
    public void setStatus(String v){status=v;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}
