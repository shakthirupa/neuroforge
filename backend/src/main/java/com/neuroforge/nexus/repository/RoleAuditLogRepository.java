package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.RoleAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface RoleAuditLogRepository extends JpaRepository<RoleAuditLog, UUID> {
    List<RoleAuditLog> findByTargetUserIdOrderByCreatedAtDesc(UUID targetUserId);
}
