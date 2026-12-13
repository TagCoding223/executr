package com.executr.repository;

import com.executr.entity.User;
import com.executr.repository.projection.StreakProjection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByProfileUsername(String profileUsername);
    
    Optional<User> findByEmail(String email);

    boolean existsByProfileUsername(String profileUsername);

    Optional<User> findById(UUID id);

    @Query("""
            SELECT u FROM User u
            WHERE u.active = true
              AND (
                    (u.lastAttemptAt IS NOT NULL AND u.lastAttemptAt < :cutoff)
                    OR (u.lastAttemptAt IS NULL AND u.createdAt < :cutoff)
                  )
            """)
    List<User> findActiveUsersInactiveSince(@Param("cutoff") LocalDateTime cutoff);

    Optional<StreakProjection> findStreakById(UUID id);
}