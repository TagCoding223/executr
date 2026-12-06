package com.executr.service;

import com.executr.dto.response.ProblemWorkspaceResponse;
import com.executr.entity.Problem;
import com.executr.entity.TestCase;
import com.executr.repository.ProblemRepository;
import com.executr.repository.TestCaseRepository;
import com.executr.repository.projection.ProblemSummaryProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import javax.annotation.Nonnull;

@Service
@RequiredArgsConstructor
public class ProblemService {

    private final ProblemRepository problemRepository;
    private final TestCaseRepository testCaseRepository;

    @Transactional(readOnly = true)
    public Page<ProblemSummaryProjection> getPaginatedProblems(@Nonnull String search, @Nonnull String difficulty, Pageable pageable) {
        boolean hasSearch = search != null && !search.trim().isEmpty();
        boolean hasDifficulty = difficulty != null && !difficulty.trim().isEmpty() && !difficulty.equalsIgnoreCase("ALL");

        Problem.Difficulty diffEnum = null;
        if (hasDifficulty) {
            try {
                diffEnum = Problem.Difficulty.valueOf(difficulty.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                hasDifficulty = false;
            }
        }

        if (hasSearch && hasDifficulty) {
            return problemRepository.findSummariesByTitleContainingIgnoreCaseAndDifficulty(search.trim(), diffEnum, pageable);
        } else if (hasSearch) {
            return problemRepository.findSummariesByTitleContainingIgnoreCase(search.trim(), pageable);
        } else if (hasDifficulty) {
            return problemRepository.findSummariesByDifficulty(diffEnum, pageable);
        } else {
            return problemRepository.findAllSummaries(pageable);
        }
    }

    public Problem getProblemById(Long id) {
        return problemRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Problem not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public ProblemWorkspaceResponse getProblemWorkspaceById(Long id) {
        Problem problem = getProblemById(id);

        List<ProblemWorkspaceResponse.SampleTestCaseDto> sampleCases =
                testCaseRepository.findByProblemIdAndIsSampleTrue(id).stream()
                        .map(tc -> new ProblemWorkspaceResponse.SampleTestCaseDto(
                                tc.getId(),
                                tc.getInputData(),
                                tc.getExpectedOutput()
                        ))
                        .toList();

        return new ProblemWorkspaceResponse(
                problem.getId(),
                problem.getTitle(),
                problem.getSlug(),
                problem.getDifficulty(),
                problem.getDescription(),
                problem.getConstraints(),
                problem.getSolutionLanguage(),
                sampleCases,
                problem.getJavaTemplate(),
                problem.getPythonTemplate(),
                problem.getCppTemplate(),
                problem.getJavascriptTemplate()
        );
    }

    @Transactional(readOnly = true)
    public List<TestCase> getAllTestCasesForSubmission(Long problemId) {
        getProblemById(problemId);
        return testCaseRepository.findByProblemId(problemId);
    }

    @Transactional
    public void recordSubmissionOutcome(Long problemId, boolean accepted) {
        Problem problem = getProblemById(problemId);
        long total = problem.getTotalAttempts() != null ? problem.getTotalAttempts() : 0L;
        long success = problem.getSuccessfulAttempts() != null ? problem.getSuccessfulAttempts() : 0L;

        problem.setTotalAttempts(total + 1);
        if (accepted) {
            problem.setSuccessfulAttempts(success + 1);
        }
        problemRepository.save(problem);
    }
}