package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.RollbackRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RollbackRecordRepository extends JpaRepository<RollbackRecord, UUID> {
    List<RollbackRecord> findAllByOrderByCreatedAtDesc();
}
