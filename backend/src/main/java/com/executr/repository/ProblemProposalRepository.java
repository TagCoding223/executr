package com.executr.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.executr.entity.ProblemProposal;
import com.executr.entity.ProblemProposal.ProposalStatus;

public interface ProblemProposalRepository extends JpaRepository<ProblemProposal, Long> {

    Long countByStatus(ProposalStatus pending);

    List<ProblemProposal> findAllByStatusOrderByCreatedAtAsc(ProposalStatus pending);
}
