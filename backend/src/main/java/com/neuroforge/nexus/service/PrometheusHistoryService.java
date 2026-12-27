package com.neuroforge.nexus.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Read-only, bounded queries for the resource monitoring charts. */
@Service
public class PrometheusHistoryService {
    private final String baseUrl;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public PrometheusHistoryService(@Value("${app.prometheus.url:http://localhost:9090}") String baseUrl,
                                    ObjectMapper mapper) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.mapper = mapper;
    }

    public record Point(long timestamp, double value) {}
    public record Series(String name, String unit, List<Point> points) {}
    public record History(String range, List<Series> series) {}

    public History history(String range) {
        int seconds = switch (range) {
            case "15m" -> 900;
            case "1h" -> 3600;
            case "6h" -> 21600;
            case "24h" -> 86400;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported time range.");
        };
        long end = Instant.now().getEpochSecond();
        int step = Math.max(15, seconds / 240);
        String jobs = "job=~\"neuroforge-nexus|neuroforge\"";
        try {
            return new History(range, List.of(
                query("Process CPU", "%", "avg(process_cpu_usage{" + jobs + "}) * 100", end, seconds, step),
                query("JVM heap", "MiB", "sum(jvm_memory_used_bytes{area=\"heap\"," + jobs + "}) / 1048576", end, seconds, step)
            ));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Prometheus request interrupted.");
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Prometheus history is unavailable. Check that Prometheus is running and reachable.");
        }
    }

    private Series query(String name, String unit, String expression, long end, int seconds, int step) throws Exception {
        String url = baseUrl + "/api/v1/query_range?query=" + URLEncoder.encode(expression, StandardCharsets.UTF_8)
            + "&start=" + (end - seconds) + "&end=" + end + "&step=" + step;
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(5)).GET().build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("Prometheus returned an error");
        JsonNode root = mapper.readTree(response.body());
        if (!"success".equals(root.path("status").asText())) throw new IllegalStateException("Invalid Prometheus response");
        var result = root.path("data").path("result");
        List<Point> points = new ArrayList<>();
        if (result.isArray() && !result.isEmpty()) {
            for (var pair : result.get(0).path("values")) {
                if (!pair.isArray() || pair.size() < 2) continue;
                try {
                    double value = Double.parseDouble(pair.get(1).asText());
                    if (Double.isFinite(value)) points.add(new Point(Math.round(pair.get(0).asDouble() * 1000), value));
                } catch (NumberFormatException ignored) { }
            }
        }
        return new Series(name, unit, List.copyOf(points));
    }
}
