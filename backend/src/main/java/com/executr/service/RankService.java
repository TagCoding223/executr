package com.executr.service;

import com.executr.entity.Problem;
import com.executr.entity.User;
import com.executr.entity.UserStats;
import com.executr.repository.UserRepository;
import com.executr.repository.UserStatsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RankService {

    private static final long SIX_HOURS_MS = 6L * 60L * 60L * 1000L;
    private static final long THREE_DAYS_MS = 3L * 24L * 60L * 60L * 1000L;
    private static final long INITIAL_DELAY_MS = 60L * 1000L;

    private final UserStatsRepository userStatsRepository;
    private final UserRepository userRepository;

    @Transactional
    public void onFirstTimeProblemSolved(User user, Problem.Difficulty difficulty) {
        UserStats stats = userStatsRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    UserStats created = new UserStats();
                    created.setUser(user);
                    return created;
                });

        stats.setTotalSolved(stats.getTotalSolved() + 1);
        if (difficulty != null) {
            switch (difficulty) {
                case EASY -> stats.setEasySolved(stats.getEasySolved() + 1);
                case MEDIUM -> stats.setMediumSolved(stats.getMediumSolved() + 1);
                case HARD -> stats.setHardSolved(stats.getHardSolved() + 1);
            }
        }

        int updatedScore = stats.calculateScore();
        stats.setScore(updatedScore);
        stats.setRankDirty(true);

        long ahead = userStatsRepository.countActiveUsersAhead(updatedScore, user.getStreak());
        stats.setGlobalRank((int) ahead + 1);

        userStatsRepository.save(stats);
    }

    /**
     * Runs every 3 days: checks user streak and lastAttemptAt.
     * Any active user with no attempt in the last 3 days is marked active = false and streak = 0.
     */
    @Scheduled(fixedRate = THREE_DAYS_MS, initialDelay = INITIAL_DELAY_MS)
    @Transactional
    public void deactivateInactiveUsersEveryThreeDays() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(3);
        List<User> staleUsers = userRepository.findActiveUsersInactiveSince(cutoff);

        if (staleUsers.isEmpty()) {
            return;
        }

        List<UserStats> dirtyStats = new ArrayList<>();
        for (User user : staleUsers) {
            user.setActive(false);
            user.setStreak(0);

            UserStats stats = user.getStats();
            if (stats != null && !stats.isRankDirty()) {
                stats.setRankDirty(true);
                dirtyStats.add(stats);
            }
        }

        userRepository.saveAll(staleUsers);
        if (!dirtyStats.isEmpty()) {
            userStatsRepository.saveAll(dirtyStats);
        }

        int updatedRanks = reconcileRanksIfNeeded();
        log.info(
                "3-day inactivity check: deactivated {} users and updated {} rank rows.",
                staleUsers.size(),
                updatedRanks
        );
    }

    /**
     * Runs every 6 hours to reconcile competition ranks.
     * Active users rank ahead of inactive users, ordered by score DESC, streak DESC.
     * Users with equal (active, score, streak) share the same rank.
     * Only persists UserStats rows whose score or globalRank actually changed.
     */
    @Scheduled(fixedRate = SIX_HOURS_MS, initialDelay = INITIAL_DELAY_MS)
    @Transactional
    public void reconcileRanksEverySixHours() {
        reconcileRanksIfNeeded();
    }

    @Transactional
    public int reconcileRanksIfNeeded() {
        List<UserStats> orderedStats = userStatsRepository.findAllOrderedForRanking();
        if (orderedStats.isEmpty()) {
            return 0;
        }

        List<UserStats> toUpdate = new ArrayList<>();
        int currentRank = 1;
        boolean hasPrevious = false;
        boolean prevActive = false;
        int prevScore = 0;
        int prevStreak = 0;

        for (int i = 0; i < orderedStats.size(); i++) {
            UserStats stats = orderedStats.get(i);
            User user = stats.getUser();

            boolean isActive = user != null && user.isActive();
            int streak = user != null ? user.getStreak() : 0;
            int expectedScore = stats.calculateScore();

            if (hasPrevious) {
                boolean sameTier = (prevActive == isActive)
                        && (prevScore == expectedScore)
                        && (prevStreak == streak);
                if (!sameTier) {
                    currentRank = i + 1;
                }
            }

            hasPrevious = true;
            prevActive = isActive;
            prevScore = expectedScore;
            prevStreak = streak;

            boolean scoreChanged = stats.getScore() != expectedScore;
            boolean rankChanged = stats.getGlobalRank() != currentRank;

            if (scoreChanged || rankChanged || stats.isRankDirty()) {
                stats.setScore(expectedScore);
                stats.setGlobalRank(currentRank);
                stats.setRankDirty(false);
                toUpdate.add(stats);
            }
        }

        if (!toUpdate.isEmpty()) {
            userStatsRepository.saveAll(toUpdate);
        }

        log.debug(
                "Rank reconciliation complete: {} of {} user_stats rows updated.",
                toUpdate.size(),
                orderedStats.size()
        );
        return toUpdate.size();
    }
}