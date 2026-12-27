package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.service.PrometheusHistoryService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ops/metrics")
@PreAuthorize("isAuthenticated()")
public class MetricsHistoryController {
    private final PrometheusHistoryService history;
    public MetricsHistoryController(PrometheusHistoryService history) { this.history = history; }

    @GetMapping("/history")
    public PrometheusHistoryService.History history(@RequestParam(defaultValue = "1h") String range) {
        return history.history(range);
    }
}
