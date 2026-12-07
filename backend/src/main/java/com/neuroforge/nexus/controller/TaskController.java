package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.TaskDto;
import com.neuroforge.nexus.entity.Priority;
import com.neuroforge.nexus.entity.TaskStatus;
import com.neuroforge.nexus.entity.UserProfile;
import com.neuroforge.nexus.service.TaskService;
import com.neuroforge.nexus.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;
    private final UserService userService;

    public TaskController(TaskService taskService, UserService userService) {
        this.taskService = taskService;
        this.userService = userService;
    }

    private UserProfile caller(Jwt jwt) {
        return userService.findByKeycloakId(jwt.getSubject());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDto.Response create(@Valid @RequestBody TaskDto.Request request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return taskService.create(request, caller(jwt));
    }

    @GetMapping
    public List<TaskDto.Response> list(
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID sprintId,
            @RequestParam(required = false) UUID assigneeId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) String search) {
        return taskService.search(projectId, sprintId, assigneeId, status, priority, search);
    }

    @GetMapping("/{id}")
    public TaskDto.Response getById(@PathVariable UUID id) {
        return taskService.getById(id);
    }

    @PutMapping("/{id}")
    public TaskDto.Response update(@PathVariable UUID id,
                                   @Valid @RequestBody TaskDto.Request request,
                                   @AuthenticationPrincipal Jwt jwt) {
        return taskService.update(id, request, caller(jwt));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        taskService.delete(id, caller(jwt));
    }

    @PatchMapping("/{id}/status")
    public TaskDto.Response updateStatus(@PathVariable UUID id,
                                         @RequestBody TaskDto.StatusRequest request,
                                         @AuthenticationPrincipal Jwt jwt) {
        return taskService.updateStatus(id, request.status(), caller(jwt));
    }

    @PatchMapping("/{id}/assignee")
    public TaskDto.Response updateAssignee(@PathVariable UUID id,
                                           @RequestBody TaskDto.AssigneeRequest request,
                                           @AuthenticationPrincipal Jwt jwt) {
        return taskService.updateAssignee(id, request.assigneeId(), caller(jwt));
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskDto.CommentResponse addComment(@PathVariable UUID id,
                                              @RequestBody TaskDto.CommentRequest request,
                                              @AuthenticationPrincipal Jwt jwt) {
        return taskService.addComment(id, request.content(), caller(jwt));
    }

    @GetMapping("/{id}/comments")
    public List<TaskDto.CommentResponse> getComments(@PathVariable UUID id) {
        return taskService.getComments(id);
    }

    @GetMapping("/{id}/activity")
    public List<TaskDto.ActivityResponse> getActivity(@PathVariable UUID id) {
        return taskService.getActivity(id);
    }
}
