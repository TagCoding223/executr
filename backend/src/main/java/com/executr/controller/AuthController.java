package com.executr.controller;

import com.executr.dto.request.TokenRequest;
import com.executr.dto.response.AuthResponse;
import com.executr.service.AuthService;
import com.executr.service.TokenService.TokenPair;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    public static final String REFRESH_COOKIE_NAME = "executr_refresh_token";

    private final AuthService authService;

    @Value("${app.jwt.refresh-cookie-secure:false}")
    private boolean cookieSecure;

    @Value("${app.jwt.refresh-cookie-same-site:Lax}")
    private String cookieSameSite;

    @PostMapping("/google")
    public ResponseEntity<AuthResponse> googleLogin(
            @RequestBody TokenRequest request,
            HttpServletRequest httpRequest
    ) {
        try {
            TokenPair pair = authService.authenticateWithGoogle(
                    request.getToken(),
                    request.getDeviceId(),
                    httpRequest
            );
            ResponseCookie cookie = buildRefreshCookie(pair.refreshToken(), pair.refreshMaxAgeSeconds());
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, cookie.toString())
                    .body(new AuthResponse(pair.accessToken()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String cookieRefreshToken,
            @RequestBody(required = false) Map<String, String> body,
            @RequestHeader(name = "X-Device-Id", required = false) String headerDeviceId,
            HttpServletRequest httpRequest
    ) {
        String rawRefresh = (cookieRefreshToken != null && !cookieRefreshToken.isBlank())
                ? cookieRefreshToken
                : (body != null ? body.get("refreshToken") : null);
        String deviceId = (headerDeviceId != null && !headerDeviceId.isBlank())
                ? headerDeviceId
                : (body != null ? body.get("deviceId") : null);

        try {
            TokenPair rotated = authService.refreshToken(rawRefresh, deviceId, httpRequest);
            ResponseCookie cookie = buildRefreshCookie(rotated.refreshToken(), rotated.refreshMaxAgeSeconds());
            return ResponseEntity.ok()
                    .header(HttpHeaders.SET_COOKIE, cookie.toString())
                    .body(new AuthResponse(rotated.accessToken()));
        } catch (SecurityException | IllegalArgumentException | org.springframework.security.core.AuthenticationException e) {
            ResponseCookie cleared = clearRefreshCookie();
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .header(HttpHeaders.SET_COOKIE, cleared.toString())
                    .build();
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE_NAME, required = false) String cookieRefreshToken,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String rawRefresh = (cookieRefreshToken != null && !cookieRefreshToken.isBlank())
                ? cookieRefreshToken
                : (body != null ? body.get("refreshToken") : null);

        authService.logout(rawRefresh);
        ResponseCookie cleared = clearRefreshCookie();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cleared.toString())
                .build();
    }

    private ResponseCookie buildRefreshCookie(String value, long maxAgeSeconds) {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path("/api/auth")
                .maxAge(maxAgeSeconds)
                .build();
    }

    private ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite(cookieSameSite)
                .path("/api/auth")
                .maxAge(0)
                .build();
    }
}