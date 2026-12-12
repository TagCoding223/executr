package com.executr.dto.response;

import java.time.LocalDateTime;

public record StreakResponse(
        int streak,
        boolean active,
        LocalDateTime lastAttemptAt
) {}