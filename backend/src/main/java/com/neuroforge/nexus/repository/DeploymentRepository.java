package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.Deployment;
import com.neuroforge.nexus.entity.Pipeline;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface DeploymentRepository extends JpaRepository<Deployment, UUID> {

    List<Deployment> findByPipelineOrderByCreatedAtDesc(Pipeline pipeline);

    List<Deployment> findTop10ByPipelineOrderByCreatedAtDesc(Pipeline pipeline);

    List<Deployment> findAllByOrderByCreatedAtDesc();
}
