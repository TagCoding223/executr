package com.executr.service;

import com.executr.entity.User;
import com.executr.repository.UserRepository;
import com.executr.service.TokenService.TokenPair;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Collections;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final TokenService tokenService;

    @Value("${spring.security.oauth2.client.registration.google.client-id}")
    private String googleClientId;

    @Value("${app.security.admin-email:your-email@gmail.com}")
    private String adminEmail;

    public TokenPair authenticateWithGoogle(
            String googleToken,
            String deviceId,
            HttpServletRequest request
    ) throws Exception {
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(),
                new GsonFactory()
        )
                .setAudience(Collections.singletonList(googleClientId))
                .build();

        GoogleIdToken idToken = verifier.verify(googleToken);
        if (idToken == null) {
            throw new IllegalArgumentException("Invalid Google token");
        }

        GoogleIdToken.Payload payload = idToken.getPayload();
        String email = payload.getEmail();

        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User newUser = new User();
            newUser.setEmail(email);
            newUser.setProfileUsername(email.split("@")[0]);
            newUser.setAvatarUrl((String) payload.get("picture"));
            newUser.setActive(true);
            newUser.setFirstName((String)payload.get("given_name"));
            newUser.setLastName((String)payload.get("family_name"));

            if (email.equalsIgnoreCase(adminEmail)) {
                newUser.setRole(User.Role.ADMIN);
            } else {
                newUser.setRole(User.Role.USER);
            }

            return userRepository.save(newUser);
        });

        return tokenService.issueTokenPair(user, request, deviceId);
    }

    public TokenPair refreshToken(
            String rawRefreshToken,
            String deviceId,
            HttpServletRequest request
    ) {
        return tokenService.rotateRefreshToken(rawRefreshToken, request, deviceId);
    }

    public void logout(String rawRefreshToken) {
        tokenService.revokeByRawToken(rawRefreshToken);
    }
}