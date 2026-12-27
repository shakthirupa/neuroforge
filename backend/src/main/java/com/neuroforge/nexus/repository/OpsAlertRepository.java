package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.AlertSeverity;
import com.neuroforge.nexus.entity.AlertStatus;
import com.neuroforge.nexus.entity.OpsAlert;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OpsAlertRepository extends JpaRepository<OpsAlert, UUID> {
    List<OpsAlert> findAllByOrderByCreatedAtDesc();
    List<OpsAlert> findByStatusOrderByCreatedAtDesc(AlertStatus status);
    long countByStatusNot(AlertStatus status);
    long countByStatusNotAndSeverity(AlertStatus status, AlertSeverity severity);
    Optional<OpsAlert> findFirstBySourceAndTitleAndStatusNot(String source, String title, AlertStatus status);
}
