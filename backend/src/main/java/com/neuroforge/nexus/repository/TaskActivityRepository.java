package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.TaskActivity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface TaskActivityRepository extends JpaRepository<TaskActivity, UUID> {
    List<TaskActivity> findByTaskIdOrderByCreatedAtAsc(UUID taskId);
    List<TaskActivity> findByTaskIdOrderByCreatedAtDesc(UUID taskId);
}
