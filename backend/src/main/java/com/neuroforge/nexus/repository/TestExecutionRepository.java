package com.neuroforge.nexus.repository;
import com.neuroforge.nexus.entity.TestExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TestExecutionRepository extends JpaRepository<TestExecution,UUID> {
    List<TestExecution> findByTestCaseIdOrderByExecutedAtDesc(UUID id);
}
