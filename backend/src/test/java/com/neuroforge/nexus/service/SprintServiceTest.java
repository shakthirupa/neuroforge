package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.SprintDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ConflictException;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.ProjectRepository;
import com.neuroforge.nexus.repository.SprintRepository;
import com.neuroforge.nexus.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SprintServiceTest {

    @Mock SprintRepository sprintRepo;
    @Mock ProjectRepository projectRepo;
    @Mock TaskRepository taskRepo;
    @InjectMocks SprintService sprintService;

    private UserProfile manager;
    private UserProfile developer;
    private Project project;
    private Sprint sprint;

    @BeforeEach
    void setUp() throws Exception {
        manager = new UserProfile();
        setId(manager, UUID.randomUUID());
        manager.setRole(Role.PROJECT_MANAGER);
        manager.setFullName("PM"); manager.setEmail("pm@test.com"); manager.setKeycloakUserId("kc-pm");

        developer = new UserProfile();
        setId(developer, UUID.randomUUID());
        developer.setRole(Role.DEVELOPER);
        developer.setFullName("Dev"); developer.setEmail("dev@test.com"); developer.setKeycloakUserId("kc-dev");

        project = new Project();
        setId(project, UUID.randomUUID());
        project.setName("Test Project"); project.setOwner(manager);
        project.setStatus(ProjectStatus.ACTIVE); project.setPriority(Priority.MEDIUM);

        sprint = new Sprint();
        setId(sprint, UUID.randomUUID());
        sprint.setName("Sprint 1"); sprint.setProject(project);
        sprint.setStatus(SprintStatus.PLANNED);
        sprint.setStartDate(LocalDate.now()); sprint.setEndDate(LocalDate.now().plusDays(14));
    }

    private void setId(Object entity, UUID id) throws Exception {
        Field f = entity.getClass().getDeclaredField("id");
        f.setAccessible(true); f.set(entity, id);
    }

    private Task makeTask(TaskStatus status, Integer storyPoints) throws Exception {
        Task t = new Task();
        setId(t, UUID.randomUUID());
        t.setTitle("Task"); t.setProject(project); t.setSprint(sprint);
        t.setCreatedBy(manager); t.setStatus(status); t.setPriority(Priority.MEDIUM);
        t.setStoryPoints(storyPoints);
        return t;
    }

    @Test
    void create_byDeveloper_throwsAccessDenied() {
        SprintDto.Request req = new SprintDto.Request("S1", null, null, project.getId(),
                LocalDate.now(), LocalDate.now().plusDays(7));
        assertThatThrownBy(() -> sprintService.create(req, developer))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void create_endBeforeStart_throwsIllegalArgument() {
        SprintDto.Request req = new SprintDto.Request("S1", null, null, project.getId(),
                LocalDate.now().plusDays(7), LocalDate.now());
        // validateDates runs before projectRepo lookup, so no stub needed
        assertThatThrownBy(() -> sprintService.create(req, manager))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void start_whenAlreadyActiveSprintExists_throwsConflict() {
        sprint.setStatus(SprintStatus.PLANNED);
        when(sprintRepo.findById(sprint.getId())).thenReturn(Optional.of(sprint));
        when(sprintRepo.findByProjectIdAndStatus(project.getId(), SprintStatus.ACTIVE))
                .thenReturn(List.of(new Sprint()));
        assertThatThrownBy(() -> sprintService.start(sprint.getId(), manager))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void start_plannedSprint_setsActive() {
        sprint.setStatus(SprintStatus.PLANNED);
        when(sprintRepo.findById(sprint.getId())).thenReturn(Optional.of(sprint));
        when(sprintRepo.findByProjectIdAndStatus(project.getId(), SprintStatus.ACTIVE)).thenReturn(List.of());
        when(sprintRepo.save(sprint)).thenReturn(sprint);
        when(taskRepo.findBySprintId(sprint.getId())).thenReturn(List.of());

        SprintDto.Response resp = sprintService.start(sprint.getId(), manager);
        assertThat(resp.status()).isEqualTo(SprintStatus.ACTIVE);
    }

    @Test
    void complete_activeSprint_setsCompleted() {
        sprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepo.findById(sprint.getId())).thenReturn(Optional.of(sprint));
        when(sprintRepo.save(sprint)).thenReturn(sprint);
        when(taskRepo.findBySprintId(sprint.getId())).thenReturn(List.of());

        SprintDto.Response resp = sprintService.complete(sprint.getId(), manager);
        assertThat(resp.status()).isEqualTo(SprintStatus.COMPLETED);
    }

    @Test
    void complete_plannedSprint_throwsIllegalState() {
        sprint.setStatus(SprintStatus.PLANNED);
        when(sprintRepo.findById(sprint.getId())).thenReturn(Optional.of(sprint));
        assertThatThrownBy(() -> sprintService.complete(sprint.getId(), manager))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void cancel_activeSprint_setsCancelled() {
        sprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepo.findById(sprint.getId())).thenReturn(Optional.of(sprint));
        when(sprintRepo.save(sprint)).thenReturn(sprint);
        when(taskRepo.findBySprintId(sprint.getId())).thenReturn(List.of());

        SprintDto.Response resp = sprintService.cancel(sprint.getId(), manager);
        assertThat(resp.status()).isEqualTo(SprintStatus.CANCELLED);
    }

    @Test
    void toResponse_calculatesStoryPointsCorrectly() throws Exception {
        Task done    = makeTask(TaskStatus.DONE,    5);
        Task todo    = makeTask(TaskStatus.TODO,    3);
        Task blocked = makeTask(TaskStatus.BLOCKED, 8);
        when(taskRepo.findBySprintId(sprint.getId())).thenReturn(List.of(done, todo, blocked));

        SprintDto.Response resp = sprintService.toResponse(sprint);

        assertThat(resp.totalStoryPoints()).isEqualTo(16);
        assertThat(resp.completedStoryPoints()).isEqualTo(5);
        assertThat(resp.remainingStoryPoints()).isEqualTo(11);
        assertThat(resp.completionPercentage()).isEqualTo(31); // 5/16*100 rounded
    }

    @Test
    void toResponse_emptySprintHasZeroPoints() {
        when(taskRepo.findBySprintId(sprint.getId())).thenReturn(List.of());
        SprintDto.Response resp = sprintService.toResponse(sprint);
        assertThat(resp.totalStoryPoints()).isZero();
        assertThat(resp.completionPercentage()).isZero();
    }

    @Test
    void delete_activeSprint_throwsIllegalState() {
        sprint.setStatus(SprintStatus.ACTIVE);
        when(sprintRepo.findById(sprint.getId())).thenReturn(Optional.of(sprint));
        assertThatThrownBy(() -> sprintService.delete(sprint.getId(), manager))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void getById_notFound_throwsResourceNotFound() {
        UUID id = UUID.randomUUID();
        when(sprintRepo.findById(id)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> sprintService.getById(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
