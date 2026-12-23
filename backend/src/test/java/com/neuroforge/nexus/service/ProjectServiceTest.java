package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.ProjectDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ConflictException;
import com.neuroforge.nexus.repository.ProjectMemberRepository;
import com.neuroforge.nexus.repository.ProjectRepository;
import com.neuroforge.nexus.repository.TeamRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    @Mock ProjectRepository projectRepo;
    @Mock ProjectMemberRepository memberRepo;
    @Mock TeamRepository teamRepo;
    @Mock UserService userService;
    @InjectMocks ProjectService projectService;

    private UserProfile admin, pm, developer;
    private Project project;

    @BeforeEach
    void setUp() throws Exception {
        admin = user(Role.ADMIN);
        pm = user(Role.PROJECT_MANAGER);
        developer = user(Role.DEVELOPER);

        project = new Project();
        setId(project, UUID.randomUUID());
        project.setName("Test Project");
        project.setOwner(pm);
        project.setStatus(ProjectStatus.PLANNING);
    }

    private UserProfile user(Role role) throws Exception {
        UserProfile u = new UserProfile();
        setId(u, UUID.randomUUID());
        u.setRole(role);
        u.setFullName("User " + role);
        u.setEmail(role.name().toLowerCase() + "@test.com");
        u.setKeycloakUserId("kc-" + role);
        return u;
    }

    private void setId(Object entity, UUID id) throws Exception {
        Field f = entity.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(entity, id);
    }

    @Test
    void create_projectManager_success() {
        ProjectDto.Request req = new ProjectDto.Request("New Project", "Desc", ProjectStatus.PLANNING, Priority.MEDIUM, null, null);
        when(projectRepo.save(any())).thenReturn(project);
        when(memberRepo.save(any())).thenReturn(new ProjectMember());

        ProjectDto.Response result = projectService.create(req, pm);

        assertThat(result).isNotNull();
        verify(projectRepo).save(any());
    }

    @Test
    void delete_nonAdmin_throwsAccessDenied() {
        assertThatThrownBy(() -> projectService.delete(project.getId(), pm))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void delete_admin_success() {
        when(projectRepo.findById(project.getId())).thenReturn(Optional.of(project));

        projectService.delete(project.getId(), admin);

        verify(projectRepo).delete(project);
    }

    @Test
    void addMember_alreadyMember_throwsConflict() {
        when(projectRepo.findById(project.getId())).thenReturn(Optional.of(project));
        when(memberRepo.existsByProjectIdAndUserId(project.getId(), developer.getId())).thenReturn(true);

        assertThatThrownBy(() -> projectService.addMember(project.getId(), developer.getId(), pm))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void getById_developerNotMember_throwsAccessDenied() {
        when(projectRepo.findById(project.getId())).thenReturn(Optional.of(project));
        when(memberRepo.existsByProjectIdAndUserId(project.getId(), developer.getId())).thenReturn(false);

        assertThatThrownBy(() -> projectService.getById(project.getId(), developer))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getById_developerIsMember_success() {
        when(projectRepo.findById(project.getId())).thenReturn(Optional.of(project));
        when(memberRepo.existsByProjectIdAndUserId(project.getId(), developer.getId())).thenReturn(true);

        ProjectDto.Response result = projectService.getById(project.getId(), developer);

        assertThat(result.id()).isEqualTo(project.getId());
    }
}
