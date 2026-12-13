package com.executr.repository;

import com.executr.entity.UserStats;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserStatsRepository extends JpaRepository<UserStats, UUID> {

    Optional<UserStats> findByUserId(UUID userId);

    @Query("""
            SELECT s FROM UserStats s
            JOIN FETCH s.user u
            ORDER BY u.active DESC, s.score DESC, u.streak DESC, s.userId ASC
            """)
    List<UserStats> findAllOrderedForRanking();

    @Query("""
            SELECT COUNT(s) FROM UserStats s
            JOIN s.user u
            WHERE u.active = true
              AND (s.score > :score OR (s.score = :score AND u.streak > :streak))
            """)
    long countActiveUsersAhead(@Param("score") int score, @Param("streak") int streak);

    long countByScoreGreaterThan(int score);

    List<UserStats> findAllByOrderByScoreDescUserIdAsc();

    @Query("SELECT COUNT(u) FROM UserStats u WHERE u.score > :score")
    long countUsersWithHigherScore(@Param("score") int score);
}