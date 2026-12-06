package com.executr.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.executr.entity.ProblemProposal;
import com.executr.entity.ProblemProposal.ProposalStatus;
import com.executr.repository.projection.ProposalSummaryProjection;

public interface ProblemProposalRepository extends JpaRepository<ProblemProposal, Long> {

    Long countByStatus(ProposalStatus status);

    @Query("""
            SELECT p.id AS id,
                   p.title AS title,
                   p.slug AS slug,
                   p.difficulty AS difficulty,
                   p.status AS status,
                   p.submitterIp AS submitterIp,
                   p.adminFeedback AS adminFeedback,
                   p.createdAt AS createdAt
            FROM ProblemProposal p
            WHERE p.status = :status
              AND (:search IS NULL OR :search = '' OR LOWER(p.title) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY p.createdAt ASC
            """)
    Page<ProposalSummaryProjection> findSummariesByStatus(
            @Param("status") ProposalStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    Optional<ProblemProposal> findBySlug(String slug);
}