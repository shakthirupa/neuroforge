package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.Sprint;
import com.neuroforge.nexus.entity.SprintStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface SprintRepository extends JpaRepository<Sprint, UUID> {
    List<Sprint> findByProjectId(UUID projectId);
    List<Sprint> findByProjectIdAndStatus(UUID projectId, SprintStatus status);
    long countByStatus(SprintStatus status);
}
