package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.PipelineRun;
import com.neuroforge.nexus.entity.PipelineStage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface PipelineStageRepository extends JpaRepository<PipelineStage, UUID> {
    void deleteByPipelineRun(PipelineRun run);
    List<PipelineStage> findByPipelineRunOrderByStageOrder(PipelineRun run);
}
