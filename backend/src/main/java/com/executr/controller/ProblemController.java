package com.executr.controller;

import com.executr.dto.response.ProblemWorkspaceResponse;
import com.executr.repository.projection.ProblemSummaryProjection;
import com.executr.service.ProblemService;
import lombok.RequiredArgsConstructor;

import javax.annotation.Nonnull;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/problems")
@RequiredArgsConstructor
public class ProblemController {

    private final ProblemService problemService;

    @GetMapping
    public ResponseEntity<Page<ProblemSummaryProjection>> getProblems(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false, defaultValue = "") @Nonnull String search,
            @RequestParam(required = false, defaultValue = "ALL") @Nonnull String difficulty) {
        int safePage = Math.max(0, page - 1);
        int safeSize = Math.max(1, Math.min(size, 50));
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<ProblemSummaryProjection> problemsPage = problemService.getPaginatedProblems(search, difficulty, pageable);
        return ResponseEntity.ok(problemsPage);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProblemWorkspaceResponse> getProblemById(@PathVariable Long id) {
        try {
            ProblemWorkspaceResponse response = problemService.getProblemWorkspaceById(id);
            return ResponseEntity.ok(response);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
}