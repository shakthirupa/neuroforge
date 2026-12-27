package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.Pipeline;
import com.neuroforge.nexus.entity.Release;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.UUID;

public interface ReleaseRepository extends JpaRepository<Release, UUID> {
    List<Release> findByPipelineOrderByCreatedAtDesc(Pipeline pipeline);
    List<Release> findAllByOrderByCreatedAtDesc();
    boolean existsByPipelineAndVersion(Pipeline pipeline, String version);
    long countByApprovalStatus(com.neuroforge.nexus.entity.ApprovalStatus status);

    @Query("SELECT COUNT(r) FROM Release r WHERE r.pipeline = :pipeline AND r.rollbackTarget = true")
    long countRollbackTargets(Pipeline pipeline);
}
