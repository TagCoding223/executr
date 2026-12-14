package com.executr.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {

    @Value("${app.jwt.secret}")
    private String secretKey;

    @Value("${app.jwt.access-expiration-ms:900000}")
    private long accessExpirationMs;

    public String extractUsername(String token) {
        return extractClaim(token, (Claims claims) -> claims != null ? claims.getSubject() : null);
    }

    public String extractDeviceId(String token) {
        return extractClaim(token, (Claims claims) -> claims != null ? claims.get("did", String.class) : null);
    }

    public String extractFingerprintHash(String token) {
        return extractClaim(token, (Claims claims) -> claims != null ? claims.get("fph", String.class) : null);
    }

    public String extractTokenType(String token) {
        return extractClaim(token, (Claims claims) -> claims != null ? claims.get("typ", String.class) : null);
    }

    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    public String generateAccessToken(
            Map<String, Object> extraClaims,
            UserDetails userDetails,
            String deviceId,
            String fingerprintHash
    ) {
        Map<String, Object> claims = new HashMap<>(extraClaims);
        claims.put("typ", "access");
        claims.put("did", deviceId);
        claims.put("fph", fingerprintHash);

        long now = System.currentTimeMillis();
        return Jwts.builder()
                .setClaims(claims)
                .setSubject(userDetails.getUsername())
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + accessExpirationMs))
                .signWith(getSignInKey(), SignatureAlgorithm.HS256)
                .compact();
    }

    public boolean isAccessTokenValid(
            String token,
            UserDetails userDetails,
            String currentDeviceId,
            String currentFingerprintHash
    ) {
        String tokenType = extractTokenType(token);
        String subject = extractUsername(token);
        String tokenDeviceId = extractDeviceId(token);
        String tokenFingerprint = extractFingerprintHash(token);

        return "access".equals(tokenType)
                && subject != null
                && subject.equals(userDetails.getUsername())
                && currentDeviceId != null
                && currentDeviceId.equals(tokenDeviceId)
                && currentFingerprintHash != null
                && currentFingerprintHash.equals(tokenFingerprint)
                && userDetails.isEnabled()
                && !isTokenExpired(token);
    }

    private boolean isTokenExpired(String token) {
        Date expiration = extractExpiration(token);
        return expiration != null && expiration.before(new Date());
    }

    private Date extractExpiration(String token) {
        return extractClaim(token, (Claims claims) -> claims != null ? claims.getExpiration() : null);
    }

    private Claims extractAllClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSignInKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private Key getSignInKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}