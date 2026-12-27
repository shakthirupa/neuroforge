package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {

    List<Task> findByProjectId(UUID projectId);
    List<Task> findBySprintId(UUID sprintId);
    List<Task> findByAssigneeId(UUID assigneeId);

    default List<Task> search(UUID projectId, UUID sprintId, UUID assigneeId,
                              TaskStatus status, Priority priority, String search) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String pattern = "%" + term.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return findAll((root, query, cb) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (projectId != null) predicates.add(cb.equal(root.get("project").get("id"), projectId));
            if (sprintId != null) predicates.add(cb.equal(root.get("sprint").get("id"), sprintId));
            if (assigneeId != null) predicates.add(cb.equal(root.get("assignee").get("id"), assigneeId));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (priority != null) predicates.add(cb.equal(root.get("priority"), priority));
            if (!term.isEmpty()) predicates.add(cb.like(cb.lower(root.get("title")), pattern, '!'));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        });
    }

    long countByStatus(TaskStatus status);
    long countByAssigneeId(UUID assigneeId);

    @Query("SELECT t.status, COUNT(t) FROM Task t GROUP BY t.status")
    List<Object[]> countByStatus();

    @Query("SELECT t.status, COUNT(t) FROM Task t WHERE t.assignee.id = :userId GROUP BY t.status")
    List<Object[]> countByStatusForAssignee(@Param("userId") UUID userId);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.assignee.id = :userId AND t.status = :status")
    long countByAssigneeIdAndStatus(@Param("userId") UUID userId, @Param("status") TaskStatus status);
}
