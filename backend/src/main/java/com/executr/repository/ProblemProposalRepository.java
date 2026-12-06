package com.executr.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.executr.entity.ProblemProposal;
import com.executr.entity.ProblemProposal.ProposalStatus;

public interface ProblemProposalRepository extends JpaRepository<ProblemProposal, Long> {

    Long countByStatus(ProposalStatus pending);

    // TODO: we can modify it to get only those information they are need on admin page not complete object from db to server to light weight communication
    List<ProblemProposal> findAllByStatusOrderByCreatedAtAsc(ProposalStatus pending);
}
