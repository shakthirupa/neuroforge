package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.Pipeline;
import com.neuroforge.nexus.entity.PipelineRun;
import com.neuroforge.nexus.entity.PipelineStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PipelineRunRepository extends JpaRepository<PipelineRun, UUID> {

    java.util.Optional<PipelineRun> findByPipelineAndBuildNumber(com.neuroforge.nexus.entity.Pipeline pipeline, int buildNumber);
    List<PipelineRun> findByPipelineOrderByBuildNumberDesc(Pipeline pipeline);

    List<PipelineRun> findTop10ByPipelineOrderByBuildNumberDesc(Pipeline pipeline);

    @Query("SELECT MAX(r.buildNumber) FROM PipelineRun r WHERE r.pipeline = :pipeline")
    Optional<Integer> findMaxBuildNumber(Pipeline pipeline);

    @Query("SELECT r FROM PipelineRun r WHERE r.pipeline = :pipeline ORDER BY r.buildNumber DESC LIMIT 1")
    Optional<PipelineRun> findLatestByPipeline(Pipeline pipeline);

    @Query("SELECT r FROM PipelineRun r JOIN FETCH r.pipeline WHERE r.status IN :statuses AND r.ghRunId IS NOT NULL")
    List<PipelineRun> findByStatusInAndGhRunIdNotNull(List<PipelineStatus> statuses);

    Optional<PipelineRun> findByGhRunId(Long ghRunId);

    long countByStatus(PipelineStatus status);

    boolean existsByPipelineAndStatus(Pipeline pipeline, PipelineStatus status);

    List<PipelineRun> findByCreatedAtAfter(java.time.LocalDateTime since);
}
