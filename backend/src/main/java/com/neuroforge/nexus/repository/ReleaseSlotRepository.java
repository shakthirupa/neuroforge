package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.ReleaseSlot;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReleaseSlotRepository extends JpaRepository<ReleaseSlot, String> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select s from ReleaseSlot s order by s.slotName")
    java.util.List<ReleaseSlot> lockAll();
}

