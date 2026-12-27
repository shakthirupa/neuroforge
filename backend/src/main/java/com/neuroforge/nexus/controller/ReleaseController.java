package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.ReleaseDto;
import com.neuroforge.nexus.service.ReleaseService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/cicd")
@PreAuthorize("isAuthenticated()")
public class ReleaseController {
    private final ReleaseService service;
    public ReleaseController(ReleaseService service) { this.service = service; }

    @GetMapping("/releases")
    public List<ReleaseDto.View> all() { return service.list(null); }
    @GetMapping("/pipelines/{id}/releases")
    public List<ReleaseDto.View> list(@PathVariable UUID id) { return service.list(id); }
    @PostMapping("/pipelines/{id}/releases")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public ReleaseDto.View create(@PathVariable UUID id, @RequestBody ReleaseDto.CreateRequest req) {
        return service.create(id, req);
    }
    @PostMapping("/releases/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN','PROJECT_MANAGER')")
    public ReleaseDto.View approve(@PathVariable UUID id) { return service.approve(id, true, null); }
    @PostMapping("/releases/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN','PROJECT_MANAGER')")
    public ReleaseDto.View reject(@PathVariable UUID id, @RequestBody ReleaseDto.RejectRequest req) {
        return service.approve(id, false, req.reason());
    }
    @PostMapping("/releases/{id}/deploy")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public ReleaseDto.DeploymentRow deploy(@PathVariable UUID id, @RequestBody ReleaseDto.DeployRequest req) {
        return service.deploy(id, req.environment());
    }
    @PostMapping("/releases/{id}/rollback")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public ReleaseDto.RollbackResult rollback(@PathVariable UUID id, @RequestBody ReleaseDto.RollbackRequest req) {
        return service.rollback(id, req.environment(), req.reason());
    }
    @GetMapping("/rollback-history")
    public List<ReleaseDto.RollbackView> history() { return service.rollbackHistory(); }
    @PostMapping("/rollbacks/{id}/validate")
    @PreAuthorize("hasAnyRole('ADMIN','DEVOPS_ENGINEER')")
    public ReleaseDto.Validation validate(@PathVariable UUID id) { return service.validate(id); }
}
