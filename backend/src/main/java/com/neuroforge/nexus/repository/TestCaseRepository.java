package com.neuroforge.nexus.repository;
import com.neuroforge.nexus.entity.TestCase;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TestCaseRepository extends JpaRepository<TestCase,UUID> {
    List<TestCase> findByProjectIdOrderByCreatedAtDesc(UUID id);
}
