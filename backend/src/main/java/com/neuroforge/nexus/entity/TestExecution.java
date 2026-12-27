package com.neuroforge.nexus.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name="test_execution")
public class TestExecution {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) private TestCase testCase;
    @Column(nullable=false) private String result;
    @Column(columnDefinition="TEXT") private String notes;
    @Column(nullable=false) private String executedBy;
    @Column(updatable=false, nullable=false) private LocalDateTime executedAt=LocalDateTime.now();
    public UUID getId(){return id;}
    public TestCase getTestCase(){return testCase;}
    public void setTestCase(TestCase v){testCase=v;}
    public String getResult(){return result;}
    public void setResult(String v){result=v;}
    public String getNotes(){return notes;}
    public void setNotes(String v){notes=v;}
    public String getExecutedBy(){return executedBy;}
    public void setExecutedBy(String v){executedBy=v;}
    public LocalDateTime getExecutedAt(){return executedAt;}
}
