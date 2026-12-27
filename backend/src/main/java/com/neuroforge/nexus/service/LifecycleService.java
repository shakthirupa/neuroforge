package com.neuroforge.nexus.service;

import com.neuroforge.nexus.config.CurrentUser;
import com.neuroforge.nexus.dto.LifecycleDto.*;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.repository.*;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@Transactional
public class LifecycleService {
    private final ProjectRepository projects;
    private final ProjectMemberRepository members;
    private final UserProfileRepository users;
    private final RequirementRepository requirements;
    private final TestCaseRepository tests;
    private final TestExecutionRepository executions;
    private final AuditService audit;
    private final EventService events;
    public LifecycleService(ProjectRepository projects, ProjectMemberRepository members, UserProfileRepository users,
            RequirementRepository requirements, TestCaseRepository tests, TestExecutionRepository executions,
            AuditService audit, EventService events) {
        this.projects=projects; this.members=members; this.users=users; this.requirements=requirements;
        this.tests=tests; this.executions=executions; this.audit=audit; this.events=events;
    }
    private Project access(UUID id) {
        Project p=projects.findById(id).orElseThrow(()->new ResourceNotFoundException("Project not found"));
        var auth=SecurityContextHolder.getContext().getAuthentication();
        if (auth==null || !(auth.getPrincipal() instanceof Jwt jwt)) throw new AccessDeniedException("Authentication required");
        boolean privileged=auth.getAuthorities().stream().anyMatch(a->Set.of("ROLE_ADMIN","ROLE_PROJECT_MANAGER").contains(a.getAuthority()));
        if (!privileged) {
            var u=users.findByKeycloakUserId(jwt.getSubject()).orElseThrow(()->new AccessDeniedException("Profile required"));
            if (!members.existsByProjectIdAndUserId(id,u.getId())) throw new AccessDeniedException("Project membership required");
        }
        return p;
    }
    private String title(String s) {
        if (s==null || s.isBlank() || s.trim().length()>200) throw new IllegalArgumentException("Title must contain 1 to 200 characters");
        return s.trim();
    }
    private void log(String action, UUID project, UUID id) {
        audit.allowed(action,"PROJECT:"+project,"Item "+id);
        events.publish("neuroforge.lifecycle.v1",action,"INFO",Map.of("projectId",project.toString(),"itemId",id.toString()));
    }
    @Transactional(readOnly=true)
    public List<RequirementView> requirements(UUID project) {
        access(project); return requirements.findByProjectIdOrderByCreatedAtDesc(project).stream().map(RequirementView::from).toList();
    }
    public RequirementView saveRequirement(UUID project, UUID id, RequirementRequest req) {
        Project p=access(project);
        Requirement r=id==null?new Requirement():requirements.findById(id).orElseThrow(()->new ResourceNotFoundException("Requirement not found"));
        if (id!=null && !r.getProject().getId().equals(project)) throw new ResourceNotFoundException("Requirement not found in project");
        String status=req.status()==null?"DRAFT":req.status().toUpperCase(Locale.ROOT);
        if (!Set.of("DRAFT","APPROVED","IMPLEMENTED","VERIFIED").contains(status)) throw new IllegalArgumentException("Invalid requirement status");
        r.setProject(p); r.setTitle(title(req.title())); r.setDescription(req.description());
        r.setPriority(req.priority()==null?Priority.MEDIUM:req.priority()); r.setStatus(status);
        r=requirements.save(r); log(id==null?"REQUIREMENT_CREATED":"REQUIREMENT_UPDATED",project,r.getId());
        return RequirementView.from(r);
    }
    @Transactional(readOnly=true)
    public List<TestView> tests(UUID project) {
        access(project); return tests.findByProjectIdOrderByCreatedAtDesc(project).stream().map(TestView::from).toList();
    }
    public TestView saveTest(UUID project, UUID id, TestRequest req) {
        Project p=access(project);
        TestCase t=id==null?new TestCase():tests.findById(id).orElseThrow(()->new ResourceNotFoundException("Test case not found"));
        if (id!=null && !t.getProject().getId().equals(project)) throw new ResourceNotFoundException("Test case not found in project");
        Requirement r=null;
        if(req.requirementId()!=null) {
            r=requirements.findById(req.requirementId()).orElseThrow(()->new ResourceNotFoundException("Requirement not found"));
            if (!r.getProject().getId().equals(project)) throw new IllegalArgumentException("Requirement belongs to another project");
        }
        t.setProject(p); t.setRequirement(r); t.setTitle(title(req.title())); t.setSteps(req.steps()); t.setExpected(req.expected());
        t=tests.save(t); log(id==null?"TEST_CREATED":"TEST_UPDATED",project,t.getId()); return TestView.from(t);
    }
    private TestCase test(UUID project, UUID id) {
        access(project);
        var t=tests.findById(id).orElseThrow(()->new ResourceNotFoundException("Test case not found"));
        if (!t.getProject().getId().equals(project)) throw new ResourceNotFoundException("Test case not found in project");
        return t;
    }
    public ExecutionView execute(UUID project, UUID id, ExecutionRequest req) {
        TestCase t=test(project,id);
        String result=req.result()==null?"":req.result().toUpperCase(Locale.ROOT);
        if (!Set.of("PASSED","FAILED","BLOCKED").contains(result)) throw new IllegalArgumentException("Invalid test result");
        TestExecution e=new TestExecution(); e.setTestCase(t); e.setResult(result); e.setNotes(req.notes()); e.setExecutedBy(CurrentUser.email());
        e=executions.save(e); log("TEST_"+result,project,e.getId()); return ExecutionView.from(e);
    }
    @Transactional(readOnly=true)
    public List<ExecutionView> history(UUID project, UUID id) {
        test(project,id); return executions.findByTestCaseIdOrderByExecutedAtDesc(id).stream().map(ExecutionView::from).toList();
    }
}
