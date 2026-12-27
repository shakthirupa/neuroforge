package com.neuroforge.nexus.repository;

import com.neuroforge.nexus.entity.Role;
import com.neuroforge.nexus.entity.UserProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public interface UserProfileRepository extends JpaRepository<UserProfile, UUID>, JpaSpecificationExecutor<UserProfile> {

    Optional<UserProfile> findByKeycloakUserId(String keycloakUserId);

    Optional<UserProfile> findByEmail(String email);

    boolean existsByEmail(String email);

    List<UserProfile> findByRole(Role role);

    // Add predicates only for supplied filters so PostgreSQL never has to infer
    // the type of a null search parameter.
    default List<UserProfile> searchUsers(String search, Role role) {
        String term = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        String pattern = "%" + term.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        Specification<UserProfile> spec = (root, query, cb) -> {
            var predicates = new ArrayList<jakarta.persistence.criteria.Predicate>();
            if (!term.isEmpty()) {
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("fullName")), pattern, '!'),
                    cb.like(cb.lower(root.get("email")), pattern, '!')));
            }
            if (role != null) predicates.add(cb.equal(root.get("role"), role));
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        return findAll(spec);
    }

    @Query("SELECT u.role, COUNT(u) FROM UserProfile u GROUP BY u.role")
    List<Object[]> countByRole();
}
