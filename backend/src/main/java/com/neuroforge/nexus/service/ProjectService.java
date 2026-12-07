package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.ProjectDto;
import com.neuroforge.nexus.dto.UserProfileDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ConflictException;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.ProjectMemberRepository;
import com.neuroforge.nexus.repository.ProjectRepository;
import com.neuroforge.nexus.repository.TeamRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ProjectService {

    private final ProjectRepository projectRepo;
    private final ProjectMemberRepository memberRepo;
    private final TeamRepository teamRepo;
    private final UserService userService;

    public ProjectService(ProjectRepository projectRepo, ProjectMemberRepository memberRepo,
                          TeamRepository teamRepo, UserService userService) {
        this.projectRepo = projectRepo;
        this.memberRepo = memberRepo;
        this.teamRepo = teamRepo;
        this.userService = userService;
    }

    private ProjectDto.Response toResponse(Project project) {
        Team team = teamRepo.findByProjectId(project.getId()).stream().findFirst().orElse(null);
        return ProjectDto.Response.from(project, team);
    }

    @Transactional
    public ProjectDto.Response create(ProjectDto.Request request, UserProfile owner) {
        Project project = new Project();
        project.setName(request.name());
        project.setDescription(request.description());
        project.setOwner(owner);
        project.setStatus(request.status() != null ? request.status() : ProjectStatus.PLANNING);
        project.setPriority(request.priority() != null ? request.priority() : Priority.MEDIUM);
        project.setStartDate(request.startDate());
        project.setEndDate(request.endDate());
        Project saved = projectRepo.save(project);

        ProjectMember ownerMember = new ProjectMember();
        ownerMember.setProject(saved);
        ownerMember.setUser(owner);
        memberRepo.save(ownerMember);

        return toResponse(saved);
    }

    public List<ProjectDto.Response> search(String search, ProjectStatus status, UserProfile caller) {
        boolean isPrivileged = caller.getRole() == Role.ADMIN || caller.getRole() == Role.PROJECT_MANAGER;
        List<Project> projects = isPrivileged
                ? projectRepo.searchProjects(search, status)
                : projectRepo.searchProjectsForMember(caller.getId(), search, status);
        return projects.stream().map(this::toResponse).toList();
    }

    public ProjectDto.Response getById(UUID id, UserProfile caller) {
        Project project = findById(id);
        assertAccess(project, caller);
        return toResponse(project);
    }

    @Transactional
    public ProjectDto.Response update(UUID id, ProjectDto.Request request, UserProfile caller) {
        Project project = findById(id);
        assertManagerAccess(caller);
        project.setName(request.name());
        project.setDescription(request.description());
        project.setStatus(request.status());
        project.setStartDate(request.startDate());
        project.setEndDate(request.endDate());
        return toResponse(projectRepo.save(project));
    }

    @Transactional
    public void delete(UUID id, UserProfile caller) {
        if (caller.getRole() != Role.ADMIN) throw new AccessDeniedException("Only admins can delete projects");
        projectRepo.delete(findById(id));
    }

    @Transactional
    public void addMember(UUID projectId, UUID userId, UserProfile caller) {
        Project project = findById(projectId);
        assertManagerAccess(caller);
        if (memberRepo.existsByProjectIdAndUserId(projectId, userId))
            throw new ConflictException("User is already a member of this project");
        UserProfile user = userService.findById(userId);
        ProjectMember member = new ProjectMember();
        member.setProject(project);
        member.setUser(user);
        memberRepo.save(member);
    }

    @Transactional
    public void removeMember(UUID projectId, UUID userId, UserProfile caller) {
        findById(projectId);
        assertManagerAccess(caller);
        memberRepo.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found"));
        memberRepo.deleteByProjectIdAndUserId(projectId, userId);
    }

    public List<UserProfileDto> getMembers(UUID projectId, UserProfile caller) {
        Project project = findById(projectId);
        assertAccess(project, caller);
        return memberRepo.findByProjectId(projectId).stream()
                .map(pm -> UserProfileDto.from(pm.getUser()))
                .toList();
    }

    private Project findById(UUID id) {
        return projectRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + id));
    }

    private void assertAccess(Project project, UserProfile caller) {
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.PROJECT_MANAGER) return;
        if (!memberRepo.existsByProjectIdAndUserId(project.getId(), caller.getId()))
            throw new AccessDeniedException("You are not a member of this project");
    }

    private void assertManagerAccess(UserProfile caller) {
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.PROJECT_MANAGER) return;
        throw new AccessDeniedException("Insufficient permissions");
    }
}
