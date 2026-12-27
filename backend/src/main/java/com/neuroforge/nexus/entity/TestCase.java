package com.neuroforge.nexus.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name="project_test_case")
public class TestCase {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) private Project project;
    @ManyToOne(fetch=FetchType.LAZY) private Requirement requirement;
    @Column(nullable=false) private String title;
    @Column(columnDefinition="TEXT") private String steps;
    @Column(columnDefinition="TEXT") private String expected;
    @Column(updatable=false, nullable=false) private LocalDateTime createdAt = LocalDateTime.now();
    public UUID getId(){return id;}
    public Project getProject(){return project;}
    public void setProject(Project v){project=v;}
    public Requirement getRequirement(){return requirement;}
    public void setRequirement(Requirement v){requirement=v;}
    public String getTitle(){return title;}
    public void setTitle(String v){title=v;}
    public String getSteps(){return steps;}
    public void setSteps(String v){steps=v;}
    public String getExpected(){return expected;}
    public void setExpected(String v){expected=v;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}
