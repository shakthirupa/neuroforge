package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.TeamDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ConflictException;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TeamService {

    private final TeamRepository teamRepo;
    private final TeamMemberRepository memberRepo;
    private final ProjectRepository projectRepo;
    private final UserService userService;
    private final TaskRepository taskRepo;

    public TeamService(TeamRepository teamRepo, TeamMemberRepository memberRepo,
                       ProjectRepository projectRepo, UserService userService,
                       TaskRepository taskRepo) {
        this.teamRepo = teamRepo;
        this.memberRepo = memberRepo;
        this.projectRepo = projectRepo;
        this.userService = userService;
        this.taskRepo = taskRepo;
    }

    @Transactional
    public TeamDto.Response create(TeamDto.Request req, UserProfile caller) {
        assertManagerAccess(caller);
        Team team = new Team();
        team.setName(req.name());
        team.setDescription(req.description());
        if (req.projectId() != null) {
            team.setProject(projectRepo.findById(req.projectId())
                    .orElseThrow(() -> new ResourceNotFoundException("Project not found")));
        }
        if (req.leadId() != null) {
            team.setLead(userService.findById(req.leadId()));
        }
        Team saved = teamRepo.save(team);
        return TeamDto.Response.from(saved, 0);
    }

    public List<TeamDto.Response> getAll(UUID projectId) {
        List<Team> teams = projectId != null
                ? teamRepo.findByProjectId(projectId)
                : teamRepo.findAll();
        return teams.stream().map(t -> TeamDto.Response.from(t, (int) memberRepo.countByTeamId(t.getId()))).toList();
    }

    public TeamDto.Response getById(UUID id) {
        Team team = findById(id);
        return TeamDto.Response.from(team, (int) memberRepo.countByTeamId(id));
    }

    @Transactional
    public TeamDto.Response update(UUID id, TeamDto.Request req, UserProfile caller) {
        assertManagerAccess(caller);
        Team team = findById(id);
        team.setName(req.name());
        team.setDescription(req.description());
        if (req.projectId() != null) {
            team.setProject(projectRepo.findById(req.projectId())
                    .orElseThrow(() -> new ResourceNotFoundException("Project not found")));
        }
        if (req.leadId() != null) {
            team.setLead(userService.findById(req.leadId()));
        }
        return TeamDto.Response.from(teamRepo.save(team), (int) memberRepo.countByTeamId(id));
    }

    @Transactional
    public void delete(UUID id, UserProfile caller) {
        assertManagerAccess(caller);
        teamRepo.delete(findById(id));
    }

    @Transactional
    public void addMember(UUID teamId, UUID userId, UserProfile caller) {
        assertManagerAccess(caller);
        Team team = findById(teamId);
        if (memberRepo.existsByTeamIdAndUserId(teamId, userId)) {
            throw new ConflictException("User is already a member of this team");
        }
        TeamMember tm = new TeamMember();
        tm.setTeam(team);
        tm.setUser(userService.findById(userId));
        memberRepo.save(tm);
    }

    @Transactional
    public void removeMember(UUID teamId, UUID userId, UserProfile caller) {
        assertManagerAccess(caller);
        findById(teamId);
        memberRepo.deleteByTeamIdAndUserId(teamId, userId);
    }

    public List<TeamDto.MemberResponse> getMembers(UUID teamId) {
        return memberRepo.findByTeamId(teamId).stream().map(tm -> {
            long taskCount = taskRepo.countByAssigneeId(tm.getUser().getId());
            return new TeamDto.MemberResponse(tm.getId(),
                    com.neuroforge.nexus.dto.UserProfileDto.from(tm.getUser()),
                    tm.getJoinedAt(), taskCount);
        }).toList();
    }

    private Team findById(UUID id) {
        return teamRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found: " + id));
    }

    private void assertManagerAccess(UserProfile caller) {
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.PROJECT_MANAGER) return;
        throw new AccessDeniedException("Insufficient permissions");
    }
}
