package com.executr.service;

import com.executr.dto.request.UserProfileUpdateDto;
import com.executr.dto.response.UserProfileResponse;
import com.executr.entity.Problem;
import com.executr.entity.User;
import com.executr.entity.UserStats;
import com.executr.repository.ProblemRepository;
import com.executr.repository.SubmissionRepository;
import com.executr.repository.UserRepository;
import com.executr.repository.UserStatsRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final UserStatsRepository userStatsRepository;
    private final SubmissionRepository submissionRepository;
    private final ProblemRepository problemRepository;

    public UserProfileResponse getUserProfile(UUID userId, User existUserObj) { // existUserObj use to prevent refetch from db
        User user;
        if (existUserObj == null){
            user = userRepository.findById(userId) 
            .orElseThrow(() -> new RuntimeException("User not found"));
        }else{
            user = existUserObj;
        }

        // Fetch or initialize user stats safely using cascade on the User entity
        UserStats stats = userStatsRepository.findByUserId(user.getId())
                .orElseGet(() -> {
                    UserStats defaultStats = new UserStats();
                    defaultStats.setUser(user);
                    defaultStats.setEasySolved(0);
                    defaultStats.setMediumSolved(0);
                    defaultStats.setHardSolved(0);
                    defaultStats.setTotalSolved(0);

                    int initialRank = (int) userStatsRepository.countByScoreGreaterThan(0) + 1;
                    defaultStats.setGlobalRank(initialRank);
                    defaultStats.setScore(0);
                    
                    // Attach to parent and save via userRepository to let CascadeType.ALL handle
                    // @MapsId
                    user.setStats(defaultStats);
                    userRepository.save(user);
                    return defaultStats;
                });

        // Get total available problems per difficulty for progress bar percentages
        long totalEasy = problemRepository.countByDifficulty(Problem.Difficulty.EASY);
        long totalMedium = problemRepository.countByDifficulty(Problem.Difficulty.MEDIUM);
        long totalHard = problemRepository.countByDifficulty(Problem.Difficulty.HARD);

        UserProfileResponse response = new UserProfileResponse();
        response.setFirstName(user.getFirstName());
        response.setLastName(user.getLastName());
        response.setUsername("@" + user.getProfileUsername());
        response.setEmail(user.getEmail());
        response.setJoinDate(user.getCreatedAt() != null
                ? "Joined " + user.getCreatedAt().format(DateTimeFormatter.ofPattern("MMMM yyyy"))
                : "Joined recently");
        response.setLocation(user.getLocation() != null ? user.getLocation() : "Remote / India");
        response.setAvatar(user.getAvatarUrl() != null ? user.getAvatarUrl()
                : "https://api.dicebear.com/7.x/avataaars/svg?seed=" + user.getProfileUsername());

        UserProfileResponse.StatsDto statsDto = new UserProfileResponse.StatsDto();
        statsDto.setRank(stats.getGlobalRank());
        statsDto.setTotalSolved(stats.getTotalSolved());

        UserProfileResponse.DifficultyStat easy = new UserProfileResponse.DifficultyStat();
        easy.setSolved(stats.getEasySolved());
        easy.setTotal(totalEasy > 0 ? totalEasy : 1);
        statsDto.setEasy(easy);

        UserProfileResponse.DifficultyStat medium = new UserProfileResponse.DifficultyStat();
        medium.setSolved(stats.getMediumSolved());
        medium.setTotal(totalMedium > 0 ? totalMedium : 1);
        statsDto.setMedium(medium);

        UserProfileResponse.DifficultyStat hard = new UserProfileResponse.DifficultyStat();
        hard.setSolved(stats.getHardSolved());
        hard.setTotal(totalHard > 0 ? totalHard : 1);
        statsDto.setHard(hard);

        response.setStats(statsDto);

        // Fetch recent submissions
        var submissions = submissionRepository.findTop10ByUserIdOrderBySubmittedAtDesc(user.getId());
        List<UserProfileResponse.SubmissionDto> subDtos = submissions.stream().map(sub -> {
            UserProfileResponse.SubmissionDto dto = new UserProfileResponse.SubmissionDto();
            dto.setId(sub.getId());
            dto.setTitle(sub.getProblem() != null ? sub.getProblem().getTitle() : "Algorithm Problem");
            dto.setDifficulty(sub.getProblem() != null ? sub.getProblem().getDifficulty().name() : "EASY");
            dto.setLanguage(sub.getLanguage());
            dto.setStatus(sub.getStatus().name());
            dto.setTime(sub.getSubmittedAt() != null ? sub.getSubmittedAt().toString() : "Recently");
            return dto;
        }).collect(Collectors.toList());
        
        response.setRecentSubmissions(subDtos);
        return response;
    }

    @Transactional
    public UserProfileResponse updateProfile(UUID userId, UserProfileUpdateDto updateDto) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Check if username is changing and if it is already taken by another user
        if (updateDto.getUsername() != null && !updateDto.getUsername().trim().isEmpty()) {
            String newUsername = updateDto.getUsername().trim();
            if (!newUsername.equalsIgnoreCase(user.getProfileUsername())) {
                if (userRepository.existsByProfileUsername(newUsername)) {
                    throw new RuntimeException("This username is already taken. Please choose another.");
                }
                user.setProfileUsername(newUsername);
            }
        }

        if (updateDto.getLocation() != null) {
            user.setLocation(updateDto.getLocation().trim());
        }

        userRepository.save(user);

        // Return the fresh, fully populated profile response
        return getUserProfile(userId, user); // because this a transaction so if anything goes wrong then rollback so if everything is fine so why we refetch complete user object again from db
    }

    
}