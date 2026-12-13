package com.executr.repository.projection;

import java.time.LocalDateTime;

public interface StreakProjection {
    int getStreak();
    boolean getActive();
    LocalDateTime getLastAttemptAt();
}
