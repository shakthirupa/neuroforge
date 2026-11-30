package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.TaskDto;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class TaskService {

    private final TaskRepository taskRepo;
    private final TaskCommentRepository commentRepo;
    private final TaskActivityRepository activityRepo;
    private final ProjectRepository projectRepo;
    private final SprintRepository sprintRepo;
    private final UserService userService;

    public TaskService(TaskRepository taskRepo, TaskCommentRepository commentRepo,
                       TaskActivityRepository activityRepo, ProjectRepository projectRepo,
                       SprintRepository sprintRepo, UserService userService) {
        this.taskRepo = taskRepo;
        this.commentRepo = commentRepo;
        this.activityRepo = activityRepo;
        this.projectRepo = projectRepo;
        this.sprintRepo = sprintRepo;
        this.userService = userService;
    }

    @Transactional
    public TaskDto.Response create(TaskDto.Request req, UserProfile caller) {
        assertCanManageTasks(caller);
        Task task = new Task();
        task.setTitle(req.title());
        task.setDescription(req.description());
        task.setProject(projectRepo.findById(req.projectId())
                .orElseThrow(() -> new ResourceNotFoundException("Project not found")));
        if (req.sprintId() != null) {
            Sprint sprint = sprintRepo.findById(req.sprintId())
                    .orElseThrow(() -> new ResourceNotFoundException("Sprint not found"));
            if (!sprint.getProject().getId().equals(req.projectId())) {
                throw new IllegalArgumentException("Sprint does not belong to the specified project");
            }
            task.setSprint(sprint);
        }
        if (req.assigneeId() != null) task.setAssignee(userService.findById(req.assigneeId()));
        task.setCreatedBy(caller);
        task.setPriority(req.priority() != null ? req.priority() : Priority.MEDIUM);
        task.setStatus(req.status() != null ? req.status() : TaskStatus.TODO);
        task.setDueDate(req.dueDate());
        task.setStoryPoints(req.storyPoints());
        task.setEstimatedHours(req.estimatedHours());
        task.setActualHours(req.actualHours());
        Task saved = taskRepo.save(task);
        recordActivity(saved, caller, "CREATED", null, saved.getStatus().name());
        return TaskDto.Response.from(saved);
    }

    public List<TaskDto.Response> search(UUID projectId, UUID sprintId, UUID assigneeId,
                                          TaskStatus status, Priority priority, String search) {
        return taskRepo.search(projectId, sprintId, assigneeId, status, priority, search)
                .stream().map(TaskDto.Response::from).toList();
    }

    public TaskDto.Response getById(UUID id) {
        return TaskDto.Response.from(findById(id));
    }

    @Transactional
    public TaskDto.Response update(UUID id, TaskDto.Request req, UserProfile caller) {
        assertCanManageTasks(caller);
        Task task = findById(id);
        task.setTitle(req.title());
        task.setDescription(req.description());
        if (req.sprintId() != null) {
            Sprint sprint = sprintRepo.findById(req.sprintId())
                    .orElseThrow(() -> new ResourceNotFoundException("Sprint not found"));
            task.setSprint(sprint);
        } else {
            task.setSprint(null);
        }
        if (req.assigneeId() != null) {
            task.setAssignee(userService.findById(req.assigneeId()));
        }
        task.setPriority(req.priority() != null ? req.priority() : task.getPriority());
        task.setDueDate(req.dueDate());
        task.setStoryPoints(req.storyPoints());
        task.setEstimatedHours(req.estimatedHours());
        task.setActualHours(req.actualHours());
        return TaskDto.Response.from(taskRepo.save(task));
    }

    @Transactional
    public TaskDto.Response updateStatus(UUID id, TaskStatus newStatus, UserProfile caller) {
        Task task = findById(id);
        // Developers/Testers can only update their own tasks
        if (caller.getRole() == Role.DEVELOPER || caller.getRole() == Role.TESTER) {
            if (task.getAssignee() == null || !task.getAssignee().getId().equals(caller.getId())) {
                throw new AccessDeniedException("You can only update status of your own tasks");
            }
        }
        String oldStatus = task.getStatus().name();
        task.setStatus(newStatus);
        Task saved = taskRepo.save(task);
        recordActivity(saved, caller, "STATUS_CHANGED", oldStatus, newStatus.name());
        return TaskDto.Response.from(saved);
    }

    @Transactional
    public TaskDto.Response updateAssignee(UUID id, UUID assigneeId, UserProfile caller) {
        assertCanManageTasks(caller);
        Task task = findById(id);
        String oldAssignee = task.getAssignee() != null ? task.getAssignee().getFullName() : "Unassigned";
        UserProfile newAssignee = userService.findById(assigneeId);
        task.setAssignee(newAssignee);
        Task saved = taskRepo.save(task);
        recordActivity(saved, caller, "ASSIGNED", oldAssignee, newAssignee.getFullName());
        return TaskDto.Response.from(saved);
    }

    @Transactional
    public void delete(UUID id, UserProfile caller) {
        assertCanManageTasks(caller);
        taskRepo.delete(findById(id));
    }

    @Transactional
    public TaskDto.CommentResponse addComment(UUID taskId, String content, UserProfile caller) {
        Task task = findById(taskId);
        TaskComment comment = new TaskComment();
        comment.setTask(task);
        comment.setAuthor(caller);
        comment.setContent(content);
        TaskComment saved = commentRepo.save(comment);
        recordActivity(task, caller, "COMMENTED", null, content.length() > 50 ? content.substring(0, 50) + "..." : content);
        return TaskDto.CommentResponse.from(saved);
    }

    public List<TaskDto.CommentResponse> getComments(UUID taskId) {
        findById(taskId);
        return commentRepo.findByTaskIdOrderByCreatedAtAsc(taskId)
                .stream().map(TaskDto.CommentResponse::from).toList();
    }

    public List<TaskDto.ActivityResponse> getActivity(UUID taskId) {
        findById(taskId);
        return activityRepo.findByTaskIdOrderByCreatedAtDesc(taskId)
                .stream().map(TaskDto.ActivityResponse::from).toList();
    }

    private void recordActivity(Task task, UserProfile actor, String action, String oldVal, String newVal) {
        TaskActivity activity = new TaskActivity();
        activity.setTask(task);
        activity.setActor(actor);
        activity.setAction(action);
        activity.setOldValue(oldVal);
        activity.setNewValue(newVal);
        activityRepo.save(activity);
    }

    private Task findById(UUID id) {
        return taskRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + id));
    }

    private void assertCanManageTasks(UserProfile caller) {
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.PROJECT_MANAGER) return;
        throw new AccessDeniedException("Insufficient permissions to manage tasks");
    }
}
