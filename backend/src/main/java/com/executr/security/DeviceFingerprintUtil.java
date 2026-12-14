package com.executr.security;

import jakarta.servlet.http.HttpServletRequest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class DeviceFingerprintUtil {

    public static final String DEVICE_ID_HEADER = "X-Device-Id";

    private DeviceFingerprintUtil() {
    }

    public static String extractDeviceId(HttpServletRequest request, String fallbackDeviceId) {
        String headerVal = request.getHeader(DEVICE_ID_HEADER);
        String candidate = (headerVal != null && !headerVal.isBlank()) ? headerVal.trim() : fallbackDeviceId;
        if (candidate == null || candidate.isBlank()) {
            return "unknown-device";
        }
        return candidate.length() > 128 ? candidate.substring(0, 128) : candidate;
    }

    public static String computeFingerprintHash(HttpServletRequest request, String deviceId) {
        String userAgent = request.getHeader("User-Agent");
        String normalizedAgent = (userAgent != null ? userAgent.trim() : "unknown");
        String raw = deviceId + "|" + normalizedAgent;
        return sha256Hex(raw);
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}