package com.neuroforge.nexus.entity;
import jakarta.persistence.*;
@Entity
@Table(name="event_outbox",indexes=@Index(name="idx_outbox_pending",columnList="delivered,id"))
public class EventOutbox {
    @Id private Long id;
    @Column(nullable=false) private String topic;
    @Column(columnDefinition="TEXT",nullable=false) private String message;
    @Column(nullable=false) private boolean delivered;
    protected EventOutbox(){}
    public EventOutbox(Long id,String topic,String message){this.id=id;this.topic=topic;this.message=message;}
    public Long getId(){return id;}
    public String getTopic(){return topic;}
    public String getMessage(){return message;}
    public void markDelivered(){delivered=true;}
}
