package com.neuroforge.nexus.service;
import com.neuroforge.nexus.repository.EventOutboxRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.concurrent.TimeUnit;

@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnExpression("${app.kafka.enabled:false} && ${app.jobs.ops:true}")
public class KafkaOutboxPublisher {
    private final EventOutboxRepository outbox;
    private final KafkaTemplate<String,String> kafka;
    public KafkaOutboxPublisher(EventOutboxRepository outbox,KafkaTemplate<String,String> kafka){this.outbox=outbox;this.kafka=kafka;}
    @Scheduled(fixedDelay=2000)
    @Transactional
    public void deliver(){
        for(var row:outbox.findByDeliveredFalseOrderByIdAsc(PageRequest.of(0,50))){
            try {
                // A stable topic key keeps each topic's messages on one partition.
                kafka.send(row.getTopic(),row.getTopic(),row.getMessage()).get(10,TimeUnit.SECONDS);
                row.markDelivered();
            } catch (InterruptedException e) {Thread.currentThread().interrupt(); return;}
              catch (Exception e) {return;}
        }
    }
}
