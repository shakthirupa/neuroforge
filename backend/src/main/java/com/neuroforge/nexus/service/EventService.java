package com.neuroforge.nexus.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuroforge.nexus.config.CurrentUser;
import com.neuroforge.nexus.entity.SystemEvent;
import com.neuroforge.nexus.repository.SystemEventRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Domain event log. Events are stored in PostgreSQL and read by the UI through polling
 * (DB-backed fallback for the Kafka stream described in the architecture).
 */
@Service
public class EventService {

    public static final String MODE = "DB_POLL_FALLBACK";

    private final SystemEventRepository repo;
    private final com.neuroforge.nexus.repository.EventOutboxRepository outbox;
    @org.springframework.beans.factory.annotation.Value("${app.kafka.enabled:false}")
    private boolean kafkaEnabled;
    private final ObjectMapper mapper = new ObjectMapper();

    public EventService(SystemEventRepository repo, com.neuroforge.nexus.repository.EventOutboxRepository outbox) {
        this.repo = repo; this.outbox = outbox;
    }

    public String mode(){return kafkaEnabled ? "KAFKA_OUTBOX" : MODE;}
    @org.springframework.transaction.annotation.Transactional
    public SystemEvent publish(String topic, String type, String severity, Map<String, ?> payload) {
        String json;
        try {
            json = mapper.writeValueAsString(payload);
        } catch (Exception e) {
            json = String.valueOf(payload);
        }
        SystemEvent event=repo.save(new SystemEvent(topic,type,severity,CurrentUser.email(),json));
        if(kafkaEnabled) {
            try {
                String message=mapper.writeValueAsString(Map.of("id",event.getId(),"topic",topic,"type",type,
                    "severity",severity,"actor",event.getActor(),"payload",json));
                outbox.save(new com.neuroforge.nexus.entity.EventOutbox(event.getId(),topic,message));
            } catch(com.fasterxml.jackson.core.JsonProcessingException e){throw new IllegalStateException(e);}
        }
        return event;
    }

    public List<SystemEvent> recent(int limit, String topicFilter) {
        PageRequest page = PageRequest.of(0, Math.max(1, Math.min(limit, 500)));
        if (topicFilter != null && !topicFilter.isBlank()) {
            return repo.findByTopicContainingIgnoreCaseOrderByIdDesc(topicFilter.trim(), page);
        }
        return repo.findAllByOrderByIdDesc(page);
    }

    public long total() {
        return repo.count();
    }
}
