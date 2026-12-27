package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.SystemEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SystemEventRepository extends JpaRepository<SystemEvent, Long> {
    java.util.Optional<SystemEvent> findFirstByOrderByIdDesc();
    List<SystemEvent> findByIdGreaterThanOrderByIdAsc(Long id, Pageable page);
    List<SystemEvent> findAllByOrderByIdDesc(Pageable page);
    List<SystemEvent> findByTopicContainingIgnoreCaseOrderByIdDesc(String topic, Pageable page);
}

