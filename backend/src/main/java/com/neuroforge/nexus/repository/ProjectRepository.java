package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.Project;
import com.neuroforge.nexus.entity.ProjectMember;
import com.neuroforge.nexus.entity.ProjectStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.query.Param;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID>, JpaSpecificationExecutor<Project> {

    default List<Project> searchProjects(String search, ProjectStatus status) {
        return findAll(filters(null, search, status));
    }

    default List<Project> searchProjectsForMember(UUID userId, String search, ProjectStatus status) {
        if (userId == null) return List.of();
        return findAll(filters(userId, search, status));
    }

    private static Specification<Project> filters(UUID userId, String search, ProjectStatus status) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String pattern = "%" + term.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return (root, query, cb) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (!term.isEmpty()) predicates.add(cb.like(cb.lower(root.get("name")), pattern, '!'));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (userId != null) {
                var sub = query.subquery(Long.class);
                var member = sub.from(ProjectMember.class);
                sub.select(cb.literal(1L)).where(cb.equal(member.get("project"), root),
                    cb.equal(member.get("user").get("id"), userId));
                predicates.add(cb.exists(sub));
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
    }

    @Query("SELECT p.status, COUNT(p) FROM Project p GROUP BY p.status")
    List<Object[]> countByStatus();

    @Query("SELECT p.status, COUNT(p) FROM Project p JOIN ProjectMember pm ON pm.project = p WHERE pm.user.id = :userId GROUP BY p.status")
    List<Object[]> countByStatusForMember(@Param("userId") UUID userId);

    @Query("SELECT p FROM Project p ORDER BY p.createdAt DESC LIMIT 5")
    List<Project> findTop5ByOrderByCreatedAtDesc();

    @Query("SELECT p FROM Project p JOIN ProjectMember pm ON pm.project = p WHERE pm.user.id = :userId ORDER BY p.createdAt DESC LIMIT 5")
    List<Project> findTop5ForMember(@Param("userId") UUID userId);

    long countByStatus(ProjectStatus status);

    @Query("SELECT COUNT(p) FROM Project p JOIN ProjectMember pm ON pm.project = p WHERE pm.user.id = :userId AND p.status = :status")
    long countByStatusForMember(@Param("userId") UUID userId, @Param("status") ProjectStatus status);

    @Query("SELECT COUNT(p) FROM Project p JOIN ProjectMember pm ON pm.project = p WHERE pm.user.id = :userId")
    long countForMember(@Param("userId") UUID userId);
}
