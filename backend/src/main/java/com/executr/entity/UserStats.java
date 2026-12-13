package com.executr.entity;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Data
@Table(
    name = "user_stats",
    indexes = {
        @Index(name = "idx_user_stats_score", columnList = "score DESC"),
        @Index(name = "idx_user_stats_rank", columnList = "global_rank ASC")
    }
)
public class UserStats {
    @Id
    @Column(columnDefinition = "BINARY(16)")
    private UUID userId;

    @OneToOne
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    private int totalSolved = 0;
    private int easySolved = 0;
    private int mediumSolved = 0;
    private int hardSolved = 0;

    @Column(nullable = false)
    private int score = 0;

    @Column(name = "global_rank", nullable = false)
    private int globalRank = 0;

    @Column(name = "rank_dirty", nullable = false)
    private boolean rankDirty = false;

    public int calculateScore() {
        return (easySolved * 1) + (mediumSolved * 3) + (hardSolved * 5);
    }
}