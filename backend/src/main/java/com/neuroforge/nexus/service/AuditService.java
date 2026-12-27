package com.neuroforge.nexus.service;

import com.neuroforge.nexus.config.CurrentUser;
import com.neuroforge.nexus.entity.AuditEntry;
import com.neuroforge.nexus.repository.AuditEntryRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;

/** Append-only audit trail. */
@Service
public class AuditService {

    private final AuditEntryRepository repo;

    public AuditService(AuditEntryRepository repo) {
        this.repo = repo;
    }

    public AuditEntry record(String action, String resource, String outcome, String details) {
        return repo.save(new AuditEntry(CurrentUser.email(), CurrentUser.role(), action, resource, outcome, details));
    }

    public AuditEntry allowed(String action, String resource, String details) {
        return record(action, resource, "ALLOWED", details);
    }

    public List<AuditEntry> recent(int limit) {
        return repo.findAllByOrderByIdDesc(PageRequest.of(0, Math.max(1, Math.min(limit, 500))));
    }
}
