package com.executr.controller;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.executr.dto.request.ProposalRequestDto;
import com.executr.service.ProblemProposalService;
import com.executr.service.ProblemProposalService.ProposalValidationException;
import com.executr.service.RateLimitingService;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/problems/public")
@RequiredArgsConstructor
public class ProblemProposalController {

    private final RateLimitingService rateLimitingService;
    private final ProblemProposalService problemProposalService;

    @Value("${app.proposal.max-limit:3}")
    private String maxProposalsPerDay;

    @PostMapping("/propose")
    public ResponseEntity<?> submitProposal(@RequestBody ProposalRequestDto requestDto, HttpServletRequest request) {
        String clientIp = rateLimitingService.extractClientIp(request);

        int limit = 3;
        try {
            limit = Integer.parseInt(maxProposalsPerDay.trim());
        } catch (Exception ignored) {
        }

        if (!rateLimitingService.isAllowedToSubmit(clientIp)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body("Rate limit exceeded: You can only submit " + limit + " proposals per 24 hours.");
        }

        try {
            problemProposalService.createAndSaveProposal(requestDto, clientIp);
            return ResponseEntity.ok("Submission received! Your problem is queued for review.");
        } catch (ProposalValidationException ex) {
            return ResponseEntity.badRequest().body(Map.of(
                    "message", ex.getMessage(),
                    "failedCaseNumber", ex.getFailedCaseNumber(),
                    "actualOutput", ex.getActualOutput() != null ? ex.getActualOutput() : "",
                    "expectedOutput", ex.getExpectedOutput() != null ? ex.getExpectedOutput() : ""));
        }
    }
}