package com.executr.repository;

import com.executr.entity.Submission;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

    boolean existsByUserIdAndProblemIdAndStatus(
            UUID userId,
            Long problemId,
            Submission.Status status
    );

    @Query("""
            SELECT DISTINCT s.problem.id
            FROM Submission s
            WHERE s.user.id = :userId
              AND s.status = com.executr.entity.Submission$Status.ACCEPTED
            """)
    List<Long> findDistinctSolvedProblemIdsByUserId(@Param("userId") UUID userId);

    Optional<Submission> findFirstByUserIdAndProblemIdAndLanguageIgnoreCaseAndStatusOrderBySubmittedAtDescIdDesc(
            UUID userId,
            Long problemId,
            String language,
            Submission.Status status
    );

    Optional<Submission> findFirstByUserIdAndProblemIdAndStatusOrderBySubmittedAtDescIdDesc(
            UUID userId,
            Long problemId,
            Submission.Status status
    );

    Optional<Submission> findFirstByUserIdAndStatusOrderBySubmittedAtDescIdDesc(
            UUID userId,
            Submission.Status status
    );

    List<Submission> findByUserIdOrderBySubmittedAtDescIdDesc(UUID userId, Pageable pageable);

    /**
     * Checks how many times a user has successfully solved a specific problem.
     * This hits the composite index (user_id, problem_id, status) we defined in the entity,
     * making this query virtually instantaneous even with millions of rows.
     */
    @Query("SELECT COUNT(s) FROM Submission s WHERE s.user.id = :userId AND s.problem.id = :problemId AND s.status = 'ACCEPTED'")
    long countSuccessfulSubmissions(@Param("userId") UUID userId, @Param("problemId") Long problemId);

    /**
     * Fetches recent submissions for the Profile page.
     * We use JOIN FETCH to retrieve the associated Problem entity in a single query.
     * Without JOIN FETCH, rendering a list of 5 submissions would trigger 1 query for submissions + 5 separate queries for problem titles (N+1 issue).
     */
    @Query("SELECT s FROM Submission s JOIN FETCH s.problem WHERE s.user.id = :userId ORDER BY s.submittedAt DESC")
    List<Submission> findRecentSubmissionsByUserId(@Param("userId") UUID userId, Pageable pageable);

    List<Submission> findTop10ByUserIdOrderBySubmittedAtDesc(UUID userId);
}