package com.executr.repository;

import com.executr.entity.IpRateLimit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;

public interface IpRateLimitRepository extends JpaRepository<IpRateLimit, Long> {
    long countByClientIpAndCreatedAtAfter(String clientIp, LocalDateTime timestamp);
    int deleteByCreatedAtBefore(LocalDateTime cutoff);
}
