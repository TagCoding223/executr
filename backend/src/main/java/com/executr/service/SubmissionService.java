package com.executr.service;

import com.executr.dto.response.AcceptedCodeResponse;
import com.executr.dto.response.LastSolvedProblemResponse;
import com.executr.entity.Problem;
import com.executr.entity.Submission;
import com.executr.entity.User;
import com.executr.entity.UserStats;
import com.executr.repository.SubmissionRepository;
import com.executr.repository.UserRepository;
import com.executr.repository.UserStatsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class SubmissionService {

    private final SubmissionRepository submissionRepository;
    private final UserRepository userRepository;
    private final UserStatsRepository userStatsRepository;

    @Transactional
    public Submission recordSubmission(
            User user,
            Problem problem,
            String language,
            String code,
            boolean allPassed,
            String errorMessage
    ) {
        Submission.Status status = resolveStatus(allPassed, errorMessage);
        boolean alreadySolved = submissionRepository.existsByUserIdAndProblemIdAndStatus(
                user.getId(),
                problem.getId(),
                Submission.Status.ACCEPTED
        );

        Submission submission = new Submission();
        submission.setUser(user);
        submission.setProblem(problem);
        submission.setLanguage(language != null ? language.toLowerCase().trim() : "unknown");
        submission.setCode(code != null ? code : "");
        submission.setStatus(status);
        submission.setSubmittedAt(LocalDateTime.now());

        Submission saved = submissionRepository.save(submission);

        if (status == Submission.Status.ACCEPTED && !alreadySolved) {
            incrementUserStats(user, problem.getDifficulty());
        }

        return saved;
    }

    @Transactional(readOnly = true)
    public List<Long> getSolvedProblemIdsByEmail(String email) {
        User user = getUserByEmail(email);
        return submissionRepository.findDistinctSolvedProblemIdsByUserId(user.getId());
    }

    @Transactional(readOnly = true)
    public AcceptedCodeResponse getAcceptedCode(String email, Long problemId, String language) {
        User user = getUserByEmail(email);

        if (language != null && !language.isBlank()) {
            Optional<Submission> byLang = submissionRepository
                    .findFirstByUserIdAndProblemIdAndLanguageIgnoreCaseAndStatusOrderBySubmittedAtDescIdDesc(
                            user.getId(),
                            problemId,
                            language.trim(),
                            Submission.Status.ACCEPTED
                    );
            if (byLang.isPresent()) {
                Submission s = byLang.get();
                return new AcceptedCodeResponse(true, s.getLanguage(), s.getCode(), s.getSubmittedAt());
            }
        }

        return submissionRepository
                .findFirstByUserIdAndProblemIdAndStatusOrderBySubmittedAtDescIdDesc(
                        user.getId(),
                        problemId,
                        Submission.Status.ACCEPTED
                )
                .map(s -> new AcceptedCodeResponse(true, s.getLanguage(), s.getCode(), s.getSubmittedAt()))
                .orElseGet(() -> AcceptedCodeResponse.notSolved(language));
    }

    @Transactional(readOnly = true)
    public Optional<LastSolvedProblemResponse> getLastSolvedProblemByEmail(String email) {
        User user = getUserByEmail(email);
        return submissionRepository
                .findFirstByUserIdAndStatusOrderBySubmittedAtDescIdDesc(
                        user.getId(),
                        Submission.Status.ACCEPTED
                )
                .map(s -> {
                    Problem p = s.getProblem();
                    return new LastSolvedProblemResponse(
                            p.getId(),
                            p.getTitle(),
                            p.getSlug(),
                            p.getDifficulty(),
                            s.getLanguage(),
                            s.getSubmittedAt()
                    );
                });
    }

    @Transactional(readOnly = true)
    public List<Submission> getRecentSubmissionsByEmail(String email, int limit) {
        User user = getUserByEmail(email);
        int safeLimit = Math.max(1, Math.min(limit, 50));
        return submissionRepository.findByUserIdOrderBySubmittedAtDescIdDesc(
                user.getId(),
                PageRequest.of(0, safeLimit)
        );
    }

    private void incrementUserStats(User user, Problem.Difficulty difficulty) {
        UserStats stats = userStatsRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    UserStats created = new UserStats();
                    created.setUser(user);
                    return created;
                });

        stats.setTotalSolved(stats.getTotalSolved() + 1);
        if (difficulty != null) {
            switch (difficulty) {
                case EASY -> stats.setEasySolved(stats.getEasySolved() + 1);
                case MEDIUM -> stats.setMediumSolved(stats.getMediumSolved() + 1);
                case HARD -> stats.setHardSolved(stats.getHardSolved() + 1);
            }
        }
        userStatsRepository.save(stats);
    }

    private Submission.Status resolveStatus(boolean allPassed, String errorMessage) {
        if (allPassed) {
            return Submission.Status.ACCEPTED;
        }
        if (errorMessage != null) {
            String lower = errorMessage.toLowerCase();
            if (lower.contains("time limit")) {
                return Submission.Status.TIME_LIMIT_EXCEEDED;
            }
            if (lower.contains("memory limit")) {
                return Submission.Status.MEMORY_LIMIT_EXCEEDED;
            }
            if (lower.contains("compilation") || lower.contains("compile")) {
                return Submission.Status.COMPILATION_ERROR;
            }
            if (lower.contains("runtime")) {
                return Submission.Status.RUNTIME_ERROR;
            }
        }
        return Submission.Status.WRONG_ANSWER;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found with email: " + email));
    }
}