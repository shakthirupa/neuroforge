package com.neuroforge.nexus.entity;
import jakarta.persistence.*;
import java.time.Instant;
@Entity
@Table(name="availability_sample", indexes=@Index(name="idx_availability_time",columnList="sampled_at"))
public class AvailabilitySample {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="sampled_at",nullable=false) private Instant sampledAt;
    @Column(nullable=false) private boolean up;
    protected AvailabilitySample(){}
    public AvailabilitySample(Instant time, boolean up){this.sampledAt=time;this.up=up;}
    public Instant getSampledAt(){return sampledAt;}
    public boolean isUp(){return up;}
}
