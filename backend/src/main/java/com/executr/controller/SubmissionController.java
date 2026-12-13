package com.executr.controller;

import com.executr.dto.response.AcceptedCodeResponse;
import com.executr.dto.response.LastSolvedProblemResponse;
import com.executr.dto.response.SolvedProblemsResponse;
import com.executr.dto.response.StreakResponse;
import com.executr.repository.projection.StreakProjection;
import com.executr.service.SubmissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SubmissionController {

    private final SubmissionService submissionService;

    @GetMapping("/problems/solved-ids")
    public ResponseEntity<SolvedProblemsResponse> getSolvedProblemIds(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            return ResponseEntity.ok(new SolvedProblemsResponse(List.of()));
        }
        UUID userId = UUID.fromString(authentication.getName());
        List<Long> ids = submissionService.getSolvedProblemIdsByUserId(userId);
        return ResponseEntity.ok(new SolvedProblemsResponse(ids));
    }

    @GetMapping("/problems/{problemId}/accepted-code")
    public ResponseEntity<AcceptedCodeResponse> getAcceptedCode(
            @PathVariable Long problemId,
            @RequestParam(required = false) String language,
            Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            return ResponseEntity.ok(AcceptedCodeResponse.notSolved(language));
        }
        UUID userId = UUID.fromString(authentication.getName());
        return ResponseEntity.ok(
                submissionService.getAcceptedCodeByUserId(userId, problemId, language));
    }

    @GetMapping("/user/last-solved")
    public ResponseEntity<LastSolvedProblemResponse> getLastSolvedProblem(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            return ResponseEntity.noContent().build();
        }
        UUID userId = UUID.fromString(authentication.getName());
        return submissionService.getLastSolvedProblemByUserId(userId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/user/streak")
    public ResponseEntity<StreakResponse> getUserStreak(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            return ResponseEntity.ok(new StreakResponse(0, false, null));
        }
        UUID userId = UUID.fromString(authentication.getName());
        StreakProjection streakProjection = submissionService.getStreakByUserId(userId);
        return ResponseEntity.ok(new StreakResponse(streakProjection.getStreak(),streakProjection.getActive(),streakProjection.getLastAttemptAt()));
    }
}