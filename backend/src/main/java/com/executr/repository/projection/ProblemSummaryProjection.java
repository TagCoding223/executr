package com.executr.repository.projection;

import com.executr.entity.Problem.Difficulty;

public interface ProblemSummaryProjection {
    Long getId();
    String getTitle();
    String getSlug();
    Difficulty getDifficulty();
    Long getTotalAttempts();
    Long getSuccessfulAttempts();
}