package com.ailearning.tracker.authservice.controller;

import com.ailearning.tracker.authservice.model.InterestCategory;
import com.ailearning.tracker.authservice.model.LearningProfile;
import com.ailearning.tracker.authservice.model.User;
import com.ailearning.tracker.authservice.model.UserInterest;
import com.ailearning.tracker.authservice.payload.LearningProfileRequest;
import com.ailearning.tracker.authservice.payload.MessageResponse;
import com.ailearning.tracker.authservice.repository.InterestCategoryRepository;
import com.ailearning.tracker.authservice.repository.LearningProfileRepository;
import com.ailearning.tracker.authservice.repository.UserInterestRepository;
import com.ailearning.tracker.authservice.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/learning-profile")
public class LearningProfileController {

    @Autowired
    private LearningProfileRepository learningProfileRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InterestCategoryRepository interestCategoryRepository;

    @Autowired
    private UserInterestRepository userInterestRepository;

    private User getAuthenticatedUser() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        String username = principal instanceof UserDetails
                ? ((UserDetails) principal).getUsername()
                : principal.toString();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Authenticated user not found"));
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> saveProfile(@RequestBody LearningProfileRequest request) {
        return upsertProfile(request);
    }

    @GetMapping("/me")
    public ResponseEntity<?> getMyProfile() {
        User user = getAuthenticatedUser();
        Optional<LearningProfile> profileOpt = learningProfileRepository.findByUserId(user.getId());
        if (profileOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(profileOpt.get());
    }

    @PutMapping("/me")
    @Transactional
    public ResponseEntity<?> updateMyProfile(@RequestBody LearningProfileRequest request) {
        return upsertProfile(request);
    }

    private ResponseEntity<?> upsertProfile(LearningProfileRequest request) {
        if (request.getCurrentLevel() == null || request.getCurrentLevel().isBlank()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Learning experience level is required."));
        }
        if (request.getLearningObjectives() == null || request.getLearningObjectives().isEmpty()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Select at least one learning objective."));
        }
        if (request.getDailyAvailability() == null || request.getDailyAvailability().isBlank()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Daily availability is required."));
        }
        if (request.getPreferredSchedule() == null || request.getPreferredSchedule().isBlank()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Preferred schedule is required."));
        }

        User user = getAuthenticatedUser();

        LearningProfile profile = learningProfileRepository.findByUserId(user.getId())
                .orElseGet(() -> LearningProfile.builder().userId(user.getId()).build());

        profile.setCurrentLevel(request.getCurrentLevel().trim());
        profile.setLearningObjectives(String.join(", ", request.getLearningObjectives()));
        profile.setProgrammingExperience(request.getProgrammingExperience());
        profile.setProgrammingLanguages(request.getProgrammingLanguages() != null
                ? String.join(", ", request.getProgrammingLanguages())
                : "");
        profile.setDevelopmentExperience(request.getDevelopmentExperience());
        profile.setPreferredLearningStyle(request.getPreferredLearningStyle());
        profile.setDailyAvailability(request.getDailyAvailability().trim());
        profile.setPreferredSchedule(request.getPreferredSchedule().trim());

        LearningProfile saved = learningProfileRepository.save(profile);

        // Sync high-level summary fields on User & mark onboarding complete
        user.setSkillLevel(trimTo(request.getCurrentLevel(), 20));
        user.setBackground(trimTo(request.getProgrammingExperience(), 30));
        user.setLearningGoal(trimTo(request.getLearningObjectives().get(0), 30));
        user.setHoursPerDay(parseHours(request.getDailyAvailability()));
        user.setLearningStyle(trimTo(request.getPreferredLearningStyle(), 20));
        user.setOnboardingDone(true);
        userRepository.save(user);

        if (request.getInterestIds() != null && !request.getInterestIds().isEmpty()) {
            Set<Long> uniqueIds = new LinkedHashSet<>(request.getInterestIds());
            List<InterestCategory> categories = interestCategoryRepository.findAllById(uniqueIds)
                    .stream()
                    .filter(c -> Boolean.TRUE.equals(c.getActive()))
                    .collect(Collectors.toList());
            if (!categories.isEmpty()) {
                userInterestRepository.deleteByUserId(user.getId());
                userInterestRepository.flush();
                for (InterestCategory category : categories) {
                    userInterestRepository.save(UserInterest.builder()
                            .user(user)
                            .interestCategory(category)
                            .build());
                }
            }
        }

        return ResponseEntity.ok(saved);
    }

    private double parseHours(String availability) {
        if (availability == null) return 1.0;
        String lower = availability.toLowerCase();
        if (lower.contains("15")) return 0.25;
        if (lower.contains("30")) return 0.5;
        if (lower.contains("more than 2")) return 3.0;
        if (lower.contains("2")) return 2.0;
        return 1.0;
    }

    private String trimTo(String value, int maxLen) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }
}
