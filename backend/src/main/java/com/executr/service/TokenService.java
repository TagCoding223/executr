package com.executr.service;

import com.executr.entity.RefreshToken;
import com.executr.entity.User;
import com.executr.repository.RefreshTokenRepository;
import com.executr.repository.UserRepository;
import com.executr.security.DeviceFingerprintUtil;
import com.executr.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final JwtService jwtService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;

    // Default 7 days (604800000 ms)
    @Value("${app.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    public record TokenPair(String accessToken, String refreshToken, long refreshMaxAgeSeconds) {}

    @Transactional
    public TokenPair issueTokenPair(User user, HttpServletRequest request, String fallbackDeviceId) {
        if (!user.isActive()) {
            throw new DisabledException("User account is inactive");
        }

        String deviceId = DeviceFingerprintUtil.extractDeviceId(request, fallbackDeviceId);
        String fingerprintHash = DeviceFingerprintUtil.computeFingerprintHash(request, deviceId);

        // Optionally revoke prior active refresh tokens on same device so only one active chain exists
        refreshTokenRepository.revokeAllByUserIdAndDeviceId(user.getId(), deviceId);

        String rawRefreshToken = generateOpaqueRefreshToken();
        String tokenHash = DeviceFingerprintUtil.sha256Hex(rawRefreshToken);

        RefreshToken entity = new RefreshToken();
        entity.setUserId(user.getId());
        entity.setTokenHash(tokenHash);
        entity.setDeviceId(deviceId);
        entity.setFingerprintHash(fingerprintHash);
        entity.setExpiresAt(Instant.now().plusMillis(refreshExpirationMs));
        entity.setRevoked(false);
        refreshTokenRepository.save(entity);

        String accessToken = createAccessTokenForUser(user, deviceId, fingerprintHash);
        return new TokenPair(accessToken, rawRefreshToken, refreshExpirationMs / 1000L);
    }

    @Transactional
    public TokenPair rotateRefreshToken(String rawRefreshToken, HttpServletRequest request, String fallbackDeviceId) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new IllegalArgumentException("Refresh token is missing");
        }

        String tokenHash = DeviceFingerprintUtil.sha256Hex(rawRefreshToken.trim());
        RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new SecurityException("Invalid refresh token"));

        String currentDeviceId = DeviceFingerprintUtil.extractDeviceId(request, fallbackDeviceId);
        String currentFingerprintHash = DeviceFingerprintUtil.computeFingerprintHash(request, currentDeviceId);

        // Reuse detection: if an already-revoked token is replayed, revoke all tokens for this user+device
        if (stored.isRevoked()) {
            refreshTokenRepository.revokeAllByUserIdAndDeviceId(stored.getUserId(), stored.getDeviceId());
            throw new SecurityException("Refresh token reuse detected; session revoked");
        }

        if (stored.getExpiresAt().isBefore(Instant.now())) {
            stored.setRevoked(true);
            refreshTokenRepository.save(stored);
            throw new SecurityException("Refresh token expired");
        }

        // Device and fingerprint check
        if (!stored.getDeviceId().equals(currentDeviceId) || !stored.getFingerprintHash().equals(currentFingerprintHash)) {
            refreshTokenRepository.revokeAllByUserIdAndDeviceId(stored.getUserId(), stored.getDeviceId());
            throw new SecurityException("Device fingerprint mismatch; session revoked");
        }

        User user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> new SecurityException("User not found"));

        if (!user.isActive()) {
            revokeAllUserSessions(user.getId());
            throw new DisabledException("User account is inactive");
        }

        // Rotate: revoke old token and issue a new one
        String nextRawRefresh = generateOpaqueRefreshToken();
        String nextHash = DeviceFingerprintUtil.sha256Hex(nextRawRefresh);

        stored.setRevoked(true);
        stored.setReplacedByHash(nextHash);
        refreshTokenRepository.save(stored);

        RefreshToken nextEntity = new RefreshToken();
        nextEntity.setUserId(user.getId());
        nextEntity.setTokenHash(nextHash);
        nextEntity.setDeviceId(currentDeviceId);
        nextEntity.setFingerprintHash(currentFingerprintHash);
        nextEntity.setExpiresAt(Instant.now().plusMillis(refreshExpirationMs));
        nextEntity.setRevoked(false);
        refreshTokenRepository.save(nextEntity);

        String nextAccessToken = createAccessTokenForUser(user, currentDeviceId, currentFingerprintHash);
        return new TokenPair(nextAccessToken, nextRawRefresh, refreshExpirationMs / 1000L);
    }

    @Transactional
    public void revokeByRawToken(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String hash = DeviceFingerprintUtil.sha256Hex(rawRefreshToken.trim());
        refreshTokenRepository.findByTokenHash(hash).ifPresent(rt -> {
            rt.setRevoked(true);
            refreshTokenRepository.save(rt);
        });
    }

    @Transactional
    public void revokeAllUserSessions(UUID userId) {
        refreshTokenRepository.revokeAllByUserId(userId);
    }

    private String createAccessTokenForUser(User user, String deviceId, String fingerprintHash) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("role", user.getRole().name());
        return jwtService.generateAccessToken(claims, user, deviceId, fingerprintHash);
    }

    private String generateOpaqueRefreshToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}