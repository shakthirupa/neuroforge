package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.AuditEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {
    List<AuditEntry> findAllByOrderByIdDesc(Pageable page);
}
