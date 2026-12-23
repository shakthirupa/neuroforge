package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    List<Task> findByProjectId(UUID projectId);
    List<Task> findBySprintId(UUID sprintId);
    List<Task> findByAssigneeId(UUID assigneeId);

    @Query("SELECT t FROM Task t WHERE " +
           "(:projectId IS NULL OR t.project.id = :projectId) AND " +
           "(:sprintId IS NULL OR t.sprint.id = :sprintId) AND " +
           "(:assigneeId IS NULL OR t.assignee.id = :assigneeId) AND " +
           "(:status IS NULL OR t.status = :status) AND " +
           "(:priority IS NULL OR t.priority = :priority) AND " +
           "(:search IS NULL OR LOWER(t.title) LIKE LOWER(CONCAT('%',:search,'%')))")
    List<Task> search(@Param("projectId") UUID projectId,
                      @Param("sprintId") UUID sprintId,
                      @Param("assigneeId") UUID assigneeId,
                      @Param("status") TaskStatus status,
                      @Param("priority") Priority priority,
                      @Param("search") String search);

    long countByStatus(TaskStatus status);
    long countByAssigneeId(UUID assigneeId);

    @Query("SELECT t.status, COUNT(t) FROM Task t GROUP BY t.status")
    List<Object[]> countByStatus();

    @Query("SELECT t.status, COUNT(t) FROM Task t WHERE t.assignee.id = :userId GROUP BY t.status")
    List<Object[]> countByStatusForAssignee(@Param("userId") UUID userId);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.assignee.id = :userId AND t.status = :status")
    long countByAssigneeIdAndStatus(@Param("userId") UUID userId, @Param("status") TaskStatus status);
}
