package com.executr.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.executr.dto.request.ProposalRequestDto;
import com.executr.entity.Problem;
import com.executr.entity.ProblemProposal;
import com.executr.entity.ProblemProposal.ProposalStatus;
import com.executr.entity.ProposalTestCase;
import com.executr.entity.TestCase;
import com.executr.exception.ResourceNotFoundException;
import com.executr.repository.ProblemProposalRepository;
import com.executr.repository.ProblemRepository;
import com.executr.repository.TestCaseRepository;
import com.executr.repository.projection.ProposalSummaryProjection;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final ProblemProposalRepository proposalRepository;
    private final ProblemRepository problemRepository;
    private final TestCaseRepository testCaseRepository;

    public Map<String, Long> getDashboardStats() {
        Map<String, Long> stats = new HashMap<>();
        stats.put("pending", proposalRepository.countByStatus(ProposalStatus.PENDING));
        stats.put("approved", proposalRepository.countByStatus(ProposalStatus.APPROVED));
        stats.put("rejected", proposalRepository.countByStatus(ProposalStatus.REJECTED));
        return stats;
    }

    public Page<ProposalSummaryProjection> getProposalsByStatus(
            ProposalStatus status,
            String search,
            int page,
            int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        Pageable pageable = PageRequest.of(safePage, safeSize);
        String trimmedSearch = search != null ? search.trim() : "";
        return proposalRepository.findSummariesByStatus(status, trimmedSearch, pageable);
    }

    /**
     * Approves a PENDING/REJECTED proposal OR updates/syncs an already APPROVED
     * proposal
     * into both ProblemProposal and the live Problem table.
     */
    @Transactional
    public void approveOrSyncProposal(Long proposalId, ProposalRequestDto updatedData) {
        ProblemProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with id: " + proposalId));

        String previousSlug = proposal.getSlug();

        if (updatedData != null) {
            applyProposalEdits(proposal, updatedData);
        }

        String targetSlug = (proposal.getSlug() != null && !proposal.getSlug().isBlank())
                ? proposal.getSlug()
                : proposal.getTitle().toLowerCase().replaceAll("[^a-z0-9]+", "-");
        proposal.setSlug(targetSlug);

        // Find existing live Problem by current slug or previous slug (if title
        // changed)
        Problem liveProblem = problemRepository.findBySlug(targetSlug)
                .or(() -> (previousSlug != null && !previousSlug.isBlank())
                        ? problemRepository.findBySlug(previousSlug)
                        : java.util.Optional.empty())
                .orElseGet(Problem::new);

        boolean isNewProblem = (liveProblem.getId() == null);
        long existingTotalAttempts = (!isNewProblem && liveProblem.getTotalAttempts() != null)
                ? liveProblem.getTotalAttempts()
                : 0L;
        long existingSuccessAttempts = (!isNewProblem && liveProblem.getSuccessfulAttempts() != null)
                ? liveProblem.getSuccessfulAttempts()
                : 0L;

        liveProblem.setTitle(proposal.getTitle());
        liveProblem.setSlug(targetSlug);
        liveProblem.setDifficulty(Problem.Difficulty.valueOf(proposal.getDifficulty().name()));
        liveProblem.setDescription(proposal.getDescriptionMarkdown());
        liveProblem.setConstraints(proposal.getConstraints());
        liveProblem.setSolutionLanguage(proposal.getSolutionLanguage());
        liveProblem.setSolutionCode(proposal.getSolutionCode());
        liveProblem.setJavaTemplate(proposal.getJavaTemplate());
        liveProblem.setPythonTemplate(proposal.getPythonTemplate());
        liveProblem.setCppTemplate(proposal.getCppTemplate());
        liveProblem.setJavascriptTemplate(proposal.getJavascriptTemplate());
        liveProblem.setTotalAttempts(existingTotalAttempts);
        liveProblem.setSuccessfulAttempts(existingSuccessAttempts);

        Problem savedProblem = problemRepository.save(liveProblem);

        // Replace live test cases cleanly so edits/additions/removals stay in sync
        List<TestCase> existingCases = testCaseRepository.findByProblemId(savedProblem.getId());
        if (existingCases != null && !existingCases.isEmpty()) {
            testCaseRepository.deleteAll(existingCases);
        }

        List<TestCase> liveTestCases = proposal.getTestCases().stream().map(ptc -> {
            TestCase tc = new TestCase();
            tc.setInputData(ptc.getInputData());
            tc.setExpectedOutput(ptc.getExpectedOutput());
            tc.setSample(ptc.isSample());
            tc.setProblem(savedProblem);
            return tc;
        }).collect(Collectors.toList());
        testCaseRepository.saveAll(liveTestCases);

        proposal.setStatus(ProposalStatus.APPROVED);
        proposal.setAdminFeedback(null);
        proposalRepository.save(proposal);
    }

    /**
     * Rejects a proposal (including a previously APPROVED one).
     * If removeLiveProblem is true, also deletes the corresponding live Problem.
     */
    @Transactional
    public void rejectProposal(Long proposalId, String feedback, boolean removeLiveProblem) {
        ProblemProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with id: " + proposalId));

        if (removeLiveProblem && proposal.getSlug() != null && !proposal.getSlug().isBlank()) {
            deleteLiveProblemBySlug(proposal.getSlug());
        }

        String normalizedFeedback = (feedback == null || feedback.isBlank())
                ? "Does not meet platform guidelines."
                : feedback.trim();

        proposal.setStatus(ProposalStatus.REJECTED);
        proposal.setAdminFeedback(normalizedFeedback);
        proposalRepository.save(proposal);
    }

    public ProblemProposal getProposalById(Long proposalId) {
        return proposalRepository.findById(proposalId)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with id: " + proposalId));
    }

    /**
     * Deletes from proposal table ("proposal"), live problem table ("problem"),
     * or both ("both", default).
     */
    @Transactional
    public void deleteProposal(Long proposalId, String target) {
        ProblemProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with id: " + proposalId));

        String normalizedTarget = (target == null || target.isBlank()) ? "both" : target.trim().toLowerCase();

        switch (normalizedTarget) {
            case "problem" -> {
                if (proposal.getSlug() != null && !proposal.getSlug().isBlank()) {
                    deleteLiveProblemBySlug(proposal.getSlug());
                }
                proposal.setStatus(ProposalStatus.PENDING);
                proposalRepository.save(proposal);
            }
            case "proposal" -> proposalRepository.delete(proposal);
            case "both" -> {
                if (proposal.getSlug() != null && !proposal.getSlug().isBlank()) {
                    deleteLiveProblemBySlug(proposal.getSlug());
                }
                proposalRepository.delete(proposal);
            }
            default -> throw new IllegalArgumentException(
                    "Invalid delete target: " + target + " (use proposal, problem, or both)");
        }
    }

    private void deleteLiveProblemBySlug(String slug) {
        problemRepository.findBySlug(slug).ifPresent(liveProblem -> {
            List<TestCase> cases = testCaseRepository.findByProblemId(liveProblem.getId());
            if (cases != null && !cases.isEmpty()) {
                testCaseRepository.deleteAll(cases);
            }
            problemRepository.delete(liveProblem);
        });
    }

    private void applyProposalEdits(ProblemProposal proposal, ProposalRequestDto dto) {
        if (dto.getTitle() != null && !dto.getTitle().isBlank()) {
            proposal.setTitle(dto.getTitle());
            proposal.setSlug(dto.getTitle().toLowerCase().replaceAll("[^a-z0-9]+", "-"));
        }
        if (dto.getDifficulty() != null) {
            proposal.setDifficulty(dto.getDifficulty());
        }
        if (dto.getDescriptionMarkdown() != null) {
            proposal.setDescriptionMarkdown(dto.getDescriptionMarkdown());
        }
        if (dto.getConstraints() != null) {
            proposal.setConstraints(dto.getConstraints());
        }
        if (dto.getSolutionLanguage() != null) {
            proposal.setSolutionLanguage(dto.getSolutionLanguage());
        }
        if (dto.getSolutionCode() != null) {
            proposal.setSolutionCode(dto.getSolutionCode());
        }
        proposal.setJavaTemplate(dto.getJavaTemplate());
        proposal.setPythonTemplate(dto.getPythonTemplate());
        proposal.setCppTemplate(dto.getCppTemplate());
        proposal.setJavascriptTemplate(dto.getJavascriptTemplate());

        if (dto.getTestCases() != null) {
            proposal.getTestCases().clear();
            List<ProposalTestCase> mappedCases = dto.getTestCases().stream().map(tcDto -> {
                ProposalTestCase tc = new ProposalTestCase();
                tc.setInputData(tcDto.getInputData());
                tc.setExpectedOutput(tcDto.getExpectedOutput());
                tc.setSample(tcDto.isSample());
                tc.setProposal(proposal);
                return tc;
            }).collect(Collectors.toList());
            proposal.getTestCases().addAll(mappedCases);
        }
    }

    @Transactional
    public void moveToPending(Long proposalId) {
        ProblemProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with id: " + proposalId));

        if (proposal.getStatus() == ProposalStatus.PENDING) {
            return;
        }

        // When unliving an APPROVED proposal, remove it from the live problems table
        if (proposal.getStatus() == ProposalStatus.APPROVED && proposal.getSlug() != null
                && !proposal.getSlug().isBlank()) {
            deleteLiveProblemBySlug(proposal.getSlug());
        }

        proposal.setStatus(ProposalStatus.PENDING);
        proposal.setAdminFeedback(null);
        proposalRepository.save(proposal);
    }
}