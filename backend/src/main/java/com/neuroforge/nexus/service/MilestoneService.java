package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.MilestoneDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.MilestoneRepository;
import com.neuroforge.nexus.repository.ProjectRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class MilestoneService {

    private final MilestoneRepository milestoneRepo;
    private final ProjectRepository projectRepo;

    public MilestoneService(MilestoneRepository milestoneRepo, ProjectRepository projectRepo) {
        this.milestoneRepo = milestoneRepo;
        this.projectRepo = projectRepo;
    }

    public List<MilestoneDto.Response> getByProject(UUID projectId) {
        return milestoneRepo.findByProjectId(projectId).stream().map(MilestoneDto.Response::from).toList();
    }

    @Transactional
    public MilestoneDto.Response create(UUID projectId, MilestoneDto.Request req, UserProfile caller) {
        assertManagerAccess(caller);
        Project project = projectRepo.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
        Milestone m = new Milestone();
        m.setProject(project);
        m.setName(req.name());
        m.setDueDate(req.dueDate());
        m.setStatus(req.status() != null ? req.status() : MilestoneStatus.PENDING);
        return MilestoneDto.Response.from(milestoneRepo.save(m));
    }

    @Transactional
    public MilestoneDto.Response update(UUID id, MilestoneDto.Request req, UserProfile caller) {
        assertManagerAccess(caller);
        Milestone m = milestoneRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Milestone not found: " + id));
        m.setName(req.name());
        m.setDueDate(req.dueDate());
        if (req.status() != null) m.setStatus(req.status());
        return MilestoneDto.Response.from(milestoneRepo.save(m));
    }

    @Transactional
    public void delete(UUID id, UserProfile caller) {
        assertManagerAccess(caller);
        milestoneRepo.delete(milestoneRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Milestone not found: " + id)));
    }

    private void assertManagerAccess(UserProfile caller) {
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.PROJECT_MANAGER) return;
        throw new AccessDeniedException("Insufficient permissions");
    }
}
