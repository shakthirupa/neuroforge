package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.TeamMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TeamMemberRepository extends JpaRepository<TeamMember, UUID> {
    List<TeamMember> findByTeamId(UUID teamId);
    boolean existsByTeamIdAndUserId(UUID teamId, UUID userId);
    Optional<TeamMember> findByTeamIdAndUserId(UUID teamId, UUID userId);
    @Transactional
    void deleteByTeamIdAndUserId(UUID teamId, UUID userId);
    long countByTeamId(UUID teamId);
}
