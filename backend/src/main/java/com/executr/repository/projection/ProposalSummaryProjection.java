package com.executr.repository.projection;

import java.time.LocalDateTime;
import com.executr.entity.Problem.Difficulty;
import com.executr.entity.ProblemProposal.ProposalStatus;

public interface ProposalSummaryProjection {
    Long getId();
    String getTitle();
    String getSlug();
    Difficulty getDifficulty();
    ProposalStatus getStatus();
    String getSubmitterIp();
    String getAdminFeedback();
    LocalDateTime getCreatedAt();
}