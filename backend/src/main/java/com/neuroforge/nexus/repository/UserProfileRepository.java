package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.Role;
import com.neuroforge.nexus.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID> {

    Optional<UserProfile> findByKeycloakUserId(String keycloakUserId);

    Optional<UserProfile> findByEmail(String email);

    boolean existsByEmail(String email);

    List<UserProfile> findByRole(Role role);

    @Query("SELECT u FROM UserProfile u WHERE " +
           "(:search IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "AND (:role IS NULL OR u.role = :role)")
    List<UserProfile> searchUsers(@Param("search") String search, @Param("role") Role role);

    @Query("SELECT u.role, COUNT(u) FROM UserProfile u GROUP BY u.role")
    List<Object[]> countByRole();
}
