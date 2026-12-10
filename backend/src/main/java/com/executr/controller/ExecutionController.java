package com.executr.controller;

import com.executr.dto.request.CodeExecutionRequest;
import com.executr.dto.request.CodeSubmitRequest;
import com.executr.dto.response.CodeExecutionResponse;
import com.executr.dto.response.SolutionValidationResponse;
import com.executr.entity.Problem;
import com.executr.entity.TestCase;
import com.executr.entity.User;
import com.executr.repository.UserRepository;
import com.executr.service.DockerExecutionService;
import com.executr.service.ProblemService;
import com.executr.service.SubmissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
// @CrossOrigin(origins = "http://localhost:5173")
@RequiredArgsConstructor
public class ExecutionController {

    private final DockerExecutionService executionService;
    private final ProblemService problemService;
    private final SubmissionService submissionService;
    private final UserRepository userRepository;

    @PostMapping("/execute")
    public ResponseEntity<CodeExecutionResponse> executeCode(@RequestBody CodeExecutionRequest request) {
        CodeExecutionResponse response = executionService.runCode(
                request.getLanguage(),
                request.getSourceCode(),
                request.getTestCases()
        );
        return ResponseEntity.ok(response);
    }

    @PostMapping("/submit")
    public ResponseEntity<SolutionValidationResponse> submitCode(
            @RequestBody CodeSubmitRequest request,
            Authentication authentication
    ) {
        if (request.getProblemId() == null) {
            return ResponseEntity.badRequest().body(
                    SolutionValidationResponse.failure(0, "Problem ID is required for submission", "", "")
            );
        }

        Problem problem = problemService.getProblemById(request.getProblemId());
        List<TestCase> allTestCases = problemService.getAllTestCasesForSubmission(request.getProblemId());
        SolutionValidationResponse response = executionService.submitCode(
                request.getLanguage(),
                request.getCode(),
                allTestCases
        );

        problemService.recordSubmissionOutcome(request.getProblemId(), response.isAllPassed());

        if (authentication != null && authentication.isAuthenticated() && authentication.getName() != null) {
            userRepository.findByEmail(authentication.getName()).ifPresent((User user) ->
                    submissionService.recordSubmission(
                            user,
                            problem,
                            request.getLanguage(),
                            request.getCode(),
                            response.isAllPassed(),
                            response.getErrorMessage()
                    )
            );
        }

        return ResponseEntity.ok(response);
    }
}