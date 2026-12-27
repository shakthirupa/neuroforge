package com.neuroforge.nexus.service;

import com.neuroforge.nexus.config.KafkaConnectionSettings;
import com.neuroforge.nexus.repository.EventOutboxRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/** Watches broker connectivity and receives platform events. SSE replays the durable log. */
@Component
public class KafkaStreamMonitor {
    public record Status(String mode, String kafkaStatus, long received, Instant lastReceivedAt, long pendingOutbox) {}
    private final KafkaConnectionSettings settings;
    private final EventOutboxRepository outbox;
    private final EventStreamService stream;
    private final boolean enabled;
    private final String domain;
    private final AtomicLong received = new AtomicLong();
    private volatile String status = "DISABLED";
    private volatile Instant lastReceived;
    private volatile boolean running;
    private volatile KafkaConsumer<String,String> consumer;
    private Thread worker;

    public KafkaStreamMonitor(KafkaConnectionSettings settings, EventOutboxRepository outbox, EventStreamService stream,
        @Value("${app.kafka.enabled:false}") boolean enabled, @Value("${app.service.domain:all}") String domain) {
        this.settings=settings; this.outbox=outbox; this.stream=stream; this.enabled=enabled; this.domain=domain;
    }

    @PostConstruct public void start() {
        if (!enabled || !(domain.equals("all") || domain.equals("operations"))) return;
        running=true; status="CONNECTING";
        worker=Thread.ofVirtual().name("nexus-kafka-stream").start(this::consume);
    }

    private void consume() {
        var props=settings.properties();
        props.put(ConsumerConfig.GROUP_ID_CONFIG,"nexus-stream-" + UUID.randomUUID());
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG,StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG,StringDeserializer.class);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,"latest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG,false);
        props.put(ConsumerConfig.DEFAULT_API_TIMEOUT_MS_CONFIG,4000);
        props.put(ConsumerConfig.REQUEST_TIMEOUT_MS_CONFIG,60000);
        while (running) {
            try (var c = new KafkaConsumer<String,String>(props)) {
                consumer=c;
                c.subscribe(Pattern.compile("neuroforge\\.(release|alert|cicd|lifecycle)\\.v1"));
                long nextProbe=0;
                while (running) {
                    if (System.currentTimeMillis() >= nextProbe) {
                        c.listTopics(Duration.ofSeconds(4));
                        status="CONNECTED";
                        nextProbe=System.currentTimeMillis()+30000;
                    }
                    var records=c.poll(Duration.ofSeconds(1));
                    if (!records.isEmpty()) {
                        received.addAndGet(records.count()); lastReceived=Instant.now();
                        stream.dispatch();
                        c.commitSync(Duration.ofSeconds(3));
                    }
                }
            } catch (WakeupException e) {
                if (running) status="OFFLINE";
            } catch (Exception e) {
                status="OFFLINE";
            } finally { consumer=null; }
            if (running) {
                try { Thread.sleep(5000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
            }
        }
    }

    public Status status() {
        return new Status(enabled ? "KAFKA_OUTBOX_WITH_DB_REPLAY" : "DB_POLL_FALLBACK",
            status, received.get(), lastReceived, outbox.countByDeliveredFalse());
    }

    @PreDestroy public void stop() {
        running=false;
        var c=consumer; if (c!=null) c.wakeup();
        if (worker!=null) worker.interrupt();
    }
}

