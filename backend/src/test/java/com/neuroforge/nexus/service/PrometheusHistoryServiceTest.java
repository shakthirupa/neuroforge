package com.neuroforge.nexus.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class PrometheusHistoryServiceTest {
    private HttpServer server;
    private PrometheusHistoryService service;
    private final AtomicInteger requests = new AtomicInteger();
    private final AtomicBoolean fail = new AtomicBoolean();

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/query_range", exchange -> {
            requests.incrementAndGet();
            byte[] body = (fail.get() ? "{}" : """
                {"status":"success","data":{"resultType":"matrix","result":[{"values":[[1700000000,"2.5"]]}]}}
                """).getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(fail.get() ? 503 : 200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        service = new PrometheusHistoryService("http://127.0.0.1:" + server.getAddress().getPort(), new ObjectMapper());
    }

    @AfterEach
    void stop() { if (server != null) server.stop(0); }

    @Test
    void readsBothSeries() {
        var history = service.history("1h");
        assertEquals(2, requests.get());
        assertEquals("1h", history.range());
        assertEquals("Process CPU", history.series().get(0).name());
        assertEquals(new PrometheusHistoryService.Point(1700000000000L, 2.5), history.series().get(1).points().get(0));
    }

    @Test
    void rejectsUnsupportedRangeWithoutCallingPrometheus() {
        var error = assertThrows(ResponseStatusException.class, () -> service.history("unbounded"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(0, requests.get());
    }

    @Test
    void reportsUnavailablePrometheus() {
        fail.set(true);
        var error = assertThrows(ResponseStatusException.class, () -> service.history("15m"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
    }
}
