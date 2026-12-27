package com.neuroforge.nexus.repository;
import com.neuroforge.nexus.entity.EventOutbox;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Pageable;
import java.util.List;
public interface EventOutboxRepository extends JpaRepository<EventOutbox,Long> {
    long countByDeliveredFalse();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<EventOutbox> findByDeliveredFalseOrderByIdAsc(Pageable page);
}

