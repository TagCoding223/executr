package com.executr.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.executr.dto.request.ProposalRequestDto;
import com.executr.dto.response.SolutionValidationResponse;
import com.executr.entity.ProblemProposal;
import com.executr.entity.ProposalTestCase;
import com.executr.repository.ProblemProposalRepository;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProblemProposalService {

    private final ProblemProposalRepository proposalRepository;
    private final RateLimitingService rateLimitingService;
    private final DockerExecutionService dockerExecutionService;

    @Getter
    public static class ProposalValidationException extends RuntimeException {
        private final int failedCaseNumber;
        private final String actualOutput;
        private final String expectedOutput;

        public ProposalValidationException(String message, int failedCaseNumber, String actualOutput, String expectedOutput) {
            super(message);
            this.failedCaseNumber = failedCaseNumber;
            this.actualOutput = actualOutput;
            this.expectedOutput = expectedOutput;
        }
    }

    @Transactional
    public void createAndSaveProposal(ProposalRequestDto requestDto, String clientIp) {
        if (requestDto.getSolutionCode() == null || requestDto.getSolutionCode().isBlank()) {
            throw new ProposalValidationException("Reference solution code is required before submitting.", 0, "", "");
        }
        if (requestDto.getTestCases() == null || requestDto.getTestCases().isEmpty()) {
            throw new ProposalValidationException("At least one test case is required to validate the solution.", 0, "", "");
        }

        // 1. Execute reference solution against all test cases BEFORE saving to DB
        SolutionValidationResponse validation = dockerExecutionService.validateProposalCases(
                requestDto.getSolutionLanguage(),
                requestDto.getSolutionCode(),
                requestDto.getTestCases()
        );

        if (!validation.isAllPassed()) {
            int failedCaseNum = validation.getFailedIndex() >= 0 ? validation.getFailedIndex() + 1 : 1;
            throw new ProposalValidationException(
                    validation.getErrorMessage() != null ? validation.getErrorMessage() : "Reference solution failed validation.",
                    failedCaseNum,
                    validation.getActualOutput(),
                    validation.getExpectedOutput()
            );
        }

        // 2. All test cases passed -> build and save proposal to DB
        ProblemProposal proposal = new ProblemProposal();
        proposal.setTitle(requestDto.getTitle());
        proposal.setSlug(requestDto.getTitle().toLowerCase().replaceAll("[^a-z0-9]+", "-"));
        proposal.setDifficulty(requestDto.getDifficulty());
        proposal.setDescriptionMarkdown(requestDto.getDescriptionMarkdown());
        proposal.setSubmitterIp(clientIp);
        proposal.setConstraints(requestDto.getConstraints());
        proposal.setSolutionLanguage(requestDto.getSolutionLanguage());
        proposal.setSolutionCode(requestDto.getSolutionCode());
        proposal.setJavaTemplate(requestDto.getJavaTemplate());
        proposal.setPythonTemplate(requestDto.getPythonTemplate());
        proposal.setCppTemplate(requestDto.getCppTemplate());
        proposal.setJavascriptTemplate(requestDto.getJavascriptTemplate());

        List<ProposalTestCase> testCases = requestDto.getTestCases().stream().map(tcDto -> {
            ProposalTestCase tc = new ProposalTestCase();
            tc.setInputData(tcDto.getInputData());
            tc.setExpectedOutput(tcDto.getExpectedOutput());
            tc.setSample(tcDto.isSample());
            tc.setProposal(proposal);
            return tc;
        }).collect(Collectors.toList());

        proposal.setTestCases(testCases);
        proposalRepository.save(proposal);

        // 3. Record rate-limit submission only after successful save
        rateLimitingService.recordSubmission(clientIp, "/api/problems/public/propose");
    }

    @Transactional
    public void updateProposal(Long id, ProposalRequestDto requestDto) {
        ProblemProposal proposal = proposalRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Proposal not found with id: " + id));

        proposal.setTitle(requestDto.getTitle());
        proposal.setDifficulty(requestDto.getDifficulty());
        proposal.setDescriptionMarkdown(requestDto.getDescriptionMarkdown());
        proposal.setConstraints(requestDto.getConstraints());
        proposal.setSolutionLanguage(requestDto.getSolutionLanguage());
        proposal.setSolutionCode(requestDto.getSolutionCode());
        proposal.setJavaTemplate(requestDto.getJavaTemplate());
        proposal.setPythonTemplate(requestDto.getPythonTemplate());
        proposal.setCppTemplate(requestDto.getCppTemplate());
        proposal.setJavascriptTemplate(requestDto.getJavascriptTemplate());

        proposal.getTestCases().clear();

        if (requestDto.getTestCases() != null) {
            List<ProposalTestCase> updatedTestCases = requestDto.getTestCases().stream().map(tcDto -> {
                ProposalTestCase tc = new ProposalTestCase();
                tc.setInputData(tcDto.getInputData());
                tc.setExpectedOutput(tcDto.getExpectedOutput());
                tc.setSample(tcDto.isSample());
                tc.setProposal(proposal);
                return tc;
            }).collect(Collectors.toList());

            proposal.getTestCases().addAll(updatedTestCases);
        }

        proposalRepository.save(proposal);
    }
}