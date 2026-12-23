package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.Pipeline;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface PipelineRepository extends JpaRepository<Pipeline, UUID> {}
