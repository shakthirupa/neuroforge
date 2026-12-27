package com.neuroforge.nexus.repository;
import com.neuroforge.nexus.entity.Requirement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface RequirementRepository extends JpaRepository<Requirement,UUID> {
    List<Requirement> findByProjectIdOrderByCreatedAtDesc(UUID id);
}
