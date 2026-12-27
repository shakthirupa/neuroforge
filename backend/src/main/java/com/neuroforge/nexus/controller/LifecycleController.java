package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.LifecycleDto.*;
import com.neuroforge.nexus.service.LifecycleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/projects/{project}/lifecycle")
@PreAuthorize("isAuthenticated()")
public class LifecycleController {
    private final LifecycleService service;
    public LifecycleController(LifecycleService service){this.service=service;}
    @GetMapping("/requirements") public List<RequirementView> requirements(@PathVariable UUID project){return service.requirements(project);}
    @PostMapping("/requirements") @PreAuthorize("hasAnyRole('ADMIN','PROJECT_MANAGER','TECH_LEAD')")
    public RequirementView createRequirement(@PathVariable UUID project,@RequestBody RequirementRequest r){return service.saveRequirement(project,null,r);}
    @PutMapping("/requirements/{id}") @PreAuthorize("hasAnyRole('ADMIN','PROJECT_MANAGER','TECH_LEAD')")
    public RequirementView updateRequirement(@PathVariable UUID project,@PathVariable UUID id,@RequestBody RequirementRequest r){return service.saveRequirement(project,id,r);}
    @GetMapping("/tests") public List<TestView> tests(@PathVariable UUID project){return service.tests(project);}
    @PostMapping("/tests") @PreAuthorize("hasAnyRole('ADMIN','PROJECT_MANAGER','TESTER','TECH_LEAD')")
    public TestView createTest(@PathVariable UUID project,@RequestBody TestRequest r){return service.saveTest(project,null,r);}
    @PutMapping("/tests/{id}") @PreAuthorize("hasAnyRole('ADMIN','PROJECT_MANAGER','TESTER','TECH_LEAD')")
    public TestView updateTest(@PathVariable UUID project,@PathVariable UUID id,@RequestBody TestRequest r){return service.saveTest(project,id,r);}
    @PostMapping("/tests/{id}/executions") @PreAuthorize("hasAnyRole('ADMIN','TESTER','DEVELOPER','TECH_LEAD')")
    public ExecutionView execute(@PathVariable UUID project,@PathVariable UUID id,@RequestBody ExecutionRequest r){return service.execute(project,id,r);}
    @GetMapping("/tests/{id}/executions") public List<ExecutionView> history(@PathVariable UUID project,@PathVariable UUID id){return service.history(project,id);}
}
