package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.OpsDto;
import com.neuroforge.nexus.repository.SystemEventRepository;
import jakarta.annotation.PreDestroy;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Authenticated SSE delivery from the durable event log. Reconnects can replay by ID. */
@Service
public class EventStreamService {
    private final SystemEventRepository repository;
    private final EventService events;
    private final ConcurrentMap<UUID, Client> clients = new ConcurrentHashMap<>();
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();

    private static final class Client {
        final SseEmitter emitter;
        final AtomicBoolean busy = new AtomicBoolean();
        volatile long cursor;
        volatile long lastHeartbeat = System.currentTimeMillis();
        Client(SseEmitter emitter, long cursor) { this.emitter = emitter; this.cursor = cursor; }
    }

    public EventStreamService(SystemEventRepository repository, EventService events) {
        this.repository = repository;
        this.events = events;
    }

    public SseEmitter connect(Long after) {
        if (clients.size() >= 64)
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "Stream connection limit reached");
        if (after != null && after < 0) throw new IllegalArgumentException("Invalid event cursor");
        long cursor = after != null ? after :
            repository.findFirstByOrderByIdDesc().map(e -> e.getId()).orElse(0L);
        UUID id = UUID.randomUUID();
        SseEmitter emitter = new SseEmitter(300_000L);
        Client client = new Client(emitter, cursor);
        emitter.onCompletion(() -> clients.remove(id));
        emitter.onTimeout(() -> clients.remove(id));
        emitter.onError(error -> clients.remove(id));
        try {
            emitter.send(SseEmitter.event().name("connected").id(Long.toString(cursor))
                .data(Map.of("mode", events.mode(), "cursor", cursor)));
            clients.put(id, client);
        } catch (IOException | IllegalStateException e) {
            emitter.completeWithError(e);
        }
        return emitter;
    }

    @Scheduled(fixedDelay = 2000)
    public void dispatch() {
        clients.forEach((id, client) -> {
            if (client.busy.compareAndSet(false, true)) workers.submit(() -> {
                try {
                    var batch = repository.findByIdGreaterThanOrderByIdAsc(client.cursor, PageRequest.of(0, 200));
                    for (var event : batch) {
                        client.emitter.send(SseEmitter.event().name("system-event")
                            .id(event.getId().toString()).data(OpsDto.EventView.from(event)));
                        client.cursor = event.getId();
                    }
                    if (System.currentTimeMillis() - client.lastHeartbeat > 10000) {
                        client.emitter.send(SseEmitter.event().comment("heartbeat"));
                        client.lastHeartbeat = System.currentTimeMillis();
                    }
                } catch (Exception e) {
                    clients.remove(id);
                    client.emitter.complete();
                } finally {
                    client.busy.set(false);
                }
            });
        });
    }

    public int connectedCount() { return clients.size(); }

    @PreDestroy
    public void close() {
        clients.values().forEach(c -> c.emitter.complete());
        clients.clear();
        workers.close();
    }
}

