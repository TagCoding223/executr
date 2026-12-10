package com.executr.dto.response;

import com.executr.entity.Problem;

import java.time.LocalDateTime;

public record LastSolvedProblemResponse(
        Long problemId,
        String title,
        String slug,
        Problem.Difficulty difficulty,
        String language,
        LocalDateTime solvedAt
) {}