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
import com.executr.exception.InvalidProposalStateException;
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
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 50));
        Pageable pageable = PageRequest.of(safePage, safeSize);
        String trimmedSearch = search != null ? search.trim() : "";
        return proposalRepository.findSummariesByStatus(status, trimmedSearch, pageable);
    }

    @Transactional
    public void approveProposal(Long proposalId, ProposalRequestDto updatedData) {
        ProblemProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with id: " + proposalId));

        if (proposal.getStatus() == ProposalStatus.APPROVED) {
            throw new InvalidProposalStateException("Proposal is already approved and published.");
        }

        // Apply latest edits & language templates (works for both PENDING and REJECTED proposals)
        if (updatedData != null) {
            applyProposalEdits(proposal, updatedData);
        }

        String slug = (proposal.getSlug() != null && !proposal.getSlug().isBlank())
                ? proposal.getSlug()
                : proposal.getTitle().toLowerCase().replaceAll("[^a-z0-9]+", "-");
        proposal.setSlug(slug);

        // 1. Create and populate the Live Problem with complete details & templates
        Problem liveProblem = new Problem();
        liveProblem.setTitle(proposal.getTitle());
        liveProblem.setSlug(slug);
        liveProblem.setDifficulty(Problem.Difficulty.valueOf(proposal.getDifficulty().name()));
        liveProblem.setDescription(proposal.getDescriptionMarkdown());
        liveProblem.setConstraints(proposal.getConstraints());
        liveProblem.setSolutionLanguage(proposal.getSolutionLanguage());
        liveProblem.setSolutionCode(proposal.getSolutionCode());
        liveProblem.setJavaTemplate(proposal.getJavaTemplate());
        liveProblem.setPythonTemplate(proposal.getPythonTemplate());
        liveProblem.setCppTemplate(proposal.getCppTemplate());
        liveProblem.setJavascriptTemplate(proposal.getJavascriptTemplate());
        problemRepository.save(liveProblem);

        // 2. Migrate Test Cases
        List<TestCase> liveTestCases = proposal.getTestCases().stream().map(ptc -> {
            TestCase tc = new TestCase();
            tc.setInputData(ptc.getInputData());
            tc.setExpectedOutput(ptc.getExpectedOutput());
            tc.setSample(ptc.isSample());
            tc.setProblem(liveProblem);
            return tc;
        }).collect(Collectors.toList());
        testCaseRepository.saveAll(liveTestCases);

        // 3. Mark Proposal as Approved and clear rejection feedback if previously rejected
        proposal.setStatus(ProposalStatus.APPROVED);
        proposal.setAdminFeedback(null);
        proposalRepository.save(proposal);
    }

    @Transactional
    public void rejectProposal(Long proposalId, String feedback) {
        ProblemProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with id: " + proposalId));

        if (proposal.getStatus() == ProposalStatus.APPROVED) {
            throw new InvalidProposalStateException("Approved proposals cannot be rejected.");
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

    @Transactional
    public void deleteProposal(Long proposalId) {
        ProblemProposal proposal = proposalRepository.findById(proposalId)
                .orElseThrow(() -> new ResourceNotFoundException("Proposal not found with id: " + proposalId));

        // If approved, also remove the corresponding live problem (and its test cases)
        if (proposal.getStatus() == ProposalStatus.APPROVED && proposal.getSlug() != null) {
            problemRepository.findBySlug(proposal.getSlug()).ifPresent(liveProblem -> {
                List<TestCase> cases = testCaseRepository.findByProblemId(liveProblem.getId());
                if (cases != null && !cases.isEmpty()) {
                    testCaseRepository.deleteAll(cases);
                }
                problemRepository.delete(liveProblem);
            });
        }

        proposalRepository.delete(proposal);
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
}