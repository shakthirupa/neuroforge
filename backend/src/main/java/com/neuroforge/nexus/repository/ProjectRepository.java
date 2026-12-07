package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.Project;
import com.neuroforge.nexus.entity.ProjectStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    @Query("SELECT p FROM Project p WHERE " +
           "(:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "AND (:status IS NULL OR p.status = :status)")
    List<Project> searchProjects(@Param("search") String search, @Param("status") ProjectStatus status);

    @Query("SELECT p FROM Project p JOIN ProjectMember pm ON pm.project = p WHERE pm.user.id = :userId " +
           "AND (:search IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "AND (:status IS NULL OR p.status = :status)")
    List<Project> searchProjectsForMember(@Param("userId") UUID userId,
                                          @Param("search") String search,
                                          @Param("status") ProjectStatus status);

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
