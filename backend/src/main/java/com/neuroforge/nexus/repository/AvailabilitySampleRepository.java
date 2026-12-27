package com.neuroforge.nexus.repository;
import com.neuroforge.nexus.entity.AvailabilitySample;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.*;
public interface AvailabilitySampleRepository extends JpaRepository<AvailabilitySample,Long> {
    List<AvailabilitySample> findBySampledAtAfterOrderBySampledAtAsc(Instant time);
    Optional<AvailabilitySample> findFirstBySampledAtLessThanEqualOrderBySampledAtDesc(Instant time);
    void deleteBySampledAtBefore(Instant time);
}
