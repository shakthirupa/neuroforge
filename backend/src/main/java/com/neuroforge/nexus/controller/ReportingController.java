package com.neuroforge.nexus.controller;
import com.neuroforge.nexus.service.ReportingService;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/dashboard")
public class ReportingController {
    private final ReportingService reporting;
    private final org.springframework.beans.factory.ObjectProvider<com.neuroforge.nexus.service.ReportCache> cache;
    public ReportingController(ReportingService reporting, org.springframework.beans.factory.ObjectProvider<com.neuroforge.nexus.service.ReportCache> cache){
        this.reporting=reporting;this.cache=cache;
    }
    @GetMapping("/operations") public ReportingService.Report operations(){var c=cache.getIfAvailable(); return c==null?reporting.report():c.get(reporting::report);}
}
