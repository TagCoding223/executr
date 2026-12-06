package com.executr.repository;

import com.executr.entity.Problem;
import com.executr.repository.projection.ProblemSummaryProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

    // Full entity lookup when opening a specific problem
    Optional<Problem> findBySlug(String slug);

    // Lightweight summary queries for Problems directory listing
    @Query("""
            SELECT p.id AS id,
                   p.title AS title,
                   p.slug AS slug,
                   p.difficulty AS difficulty,
                   p.totalAttempts AS totalAttempts,
                   p.successfulAttempts AS successfulAttempts
            FROM Problem p
            """)
    Page<ProblemSummaryProjection> findAllSummaries(Pageable pageable);

    @Query("""
            SELECT p.id AS id,
                   p.title AS title,
                   p.slug AS slug,
                   p.difficulty AS difficulty,
                   p.totalAttempts AS totalAttempts,
                   p.successfulAttempts AS successfulAttempts
            FROM Problem p
            WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :title, '%'))
            """)
    Page<ProblemSummaryProjection> findSummariesByTitleContainingIgnoreCase(
            @Param("title") String title,
            Pageable pageable
    );

    @Query("""
            SELECT p.id AS id,
                   p.title AS title,
                   p.slug AS slug,
                   p.difficulty AS difficulty,
                   p.totalAttempts AS totalAttempts,
                   p.successfulAttempts AS successfulAttempts
            FROM Problem p
            WHERE p.difficulty = :difficulty
            """)
    Page<ProblemSummaryProjection> findSummariesByDifficulty(
            @Param("difficulty") Problem.Difficulty difficulty,
            Pageable pageable
    );

    @Query("""
            SELECT p.id AS id,
                   p.title AS title,
                   p.slug AS slug,
                   p.difficulty AS difficulty,
                   p.totalAttempts AS totalAttempts,
                   p.successfulAttempts AS successfulAttempts
            FROM Problem p
            WHERE LOWER(p.title) LIKE LOWER(CONCAT('%', :title, '%'))
              AND p.difficulty = :difficulty
            """)
    Page<ProblemSummaryProjection> findSummariesByTitleContainingIgnoreCaseAndDifficulty(
            @Param("title") String title,
            @Param("difficulty") Problem.Difficulty difficulty,
            Pageable pageable
    );

    long countByDifficulty(Problem.Difficulty difficulty);
}