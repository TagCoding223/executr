package com.executr.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.executr.entity.IpRateLimit;
import com.executr.repository.IpRateLimitRepository;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class RateLimitingService {

    private final IpRateLimitRepository ipRateLimitRepository;

    @Value("${app.proposal.max-limit:3}")
    private String maxProposalsPerDay;

    private int getMaxProposalsPerDay() {
        try {
            return Integer.parseInt(maxProposalsPerDay.trim());
        } catch (Exception e) {
            return 3;
        }
    }

    public boolean isAllowedToSubmit(String clientIp) {
        LocalDateTime twentyFourHoursAgo = LocalDateTime.now().minusHours(24);
        long recentSubmissions = ipRateLimitRepository.countByClientIpAndCreatedAtAfter(clientIp, twentyFourHoursAgo);
        return recentSubmissions < getMaxProposalsPerDay();
    }

    public String extractClientIp(HttpServletRequest request) {
        String ipAddress = request.getHeader("X-Forwarded-For");
        if (ipAddress == null || ipAddress.isEmpty() || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getRemoteAddr();
        }
        if (ipAddress != null && ipAddress.contains(",")) {
            ipAddress = ipAddress.split(",")[0].trim();
        }
        return ipAddress;
    }

    public void recordSubmission(String clientIp, String endpoint) {
        IpRateLimit log = new IpRateLimit();
        log.setClientIp(clientIp);
        log.setEndpoint(endpoint);
        ipRateLimitRepository.save(log);
    }

    @Transactional
    @Scheduled(cron = "0 0 0 * * *") // Runs automatically every day at midnight
    public void cleanupOldRateLimits() {
        LocalDateTime cutoffTime = LocalDateTime.now().minusHours(24);
        // Fixed: Called on the injected instance variable, not the class name
        ipRateLimitRepository.deleteByCreatedAtBefore(cutoffTime);
    }
}