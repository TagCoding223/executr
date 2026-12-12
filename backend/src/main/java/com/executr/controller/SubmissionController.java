package com.executr.controller;

import com.executr.dto.response.AcceptedCodeResponse;
import com.executr.dto.response.LastSolvedProblemResponse;
import com.executr.dto.response.SolvedProblemsResponse;
import com.executr.dto.response.StreakResponse;
import com.executr.service.SubmissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SubmissionController {

    private final SubmissionService submissionService;

    @GetMapping("/problems/solved-ids")
    public ResponseEntity<SolvedProblemsResponse> getSolvedProblemIds(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.ok(new SolvedProblemsResponse(List.of()));
        }
        List<Long> ids = submissionService.getSolvedProblemIdsByEmail(authentication.getName());
        return ResponseEntity.ok(new SolvedProblemsResponse(ids));
    }

    @GetMapping("/problems/{problemId}/accepted-code")
    public ResponseEntity<AcceptedCodeResponse> getAcceptedCode(
            @PathVariable Long problemId,
            @RequestParam(required = false) String language,
            Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.ok(AcceptedCodeResponse.notSolved(language));
        }
        return ResponseEntity.ok(
                submissionService.getAcceptedCode(authentication.getName(), problemId, language));
    }

    @GetMapping("/user/last-solved")
    public ResponseEntity<LastSolvedProblemResponse> getLastSolvedProblem(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.noContent().build();
        }
        return submissionService.getLastSolvedProblemByEmail(authentication.getName())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/user/streak")
    public ResponseEntity<StreakResponse> getUserStreak(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null) {
            return ResponseEntity.ok(new StreakResponse(0, false, null));
        }
        return ResponseEntity.ok(submissionService.getStreakByEmail(authentication.getName()));
    }
}