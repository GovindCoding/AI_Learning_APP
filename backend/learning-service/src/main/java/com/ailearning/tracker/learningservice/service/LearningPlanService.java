package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.model.LearningPlan;
import com.ailearning.tracker.learningservice.model.LearningProgress;
import com.ailearning.tracker.learningservice.model.ModuleEnrollment;
import com.ailearning.tracker.learningservice.repository.LearningModuleRepository;
import com.ailearning.tracker.learningservice.repository.LearningPlanRepository;
import com.ailearning.tracker.learningservice.repository.LearningProgressRepository;
import com.ailearning.tracker.learningservice.repository.ModuleEnrollmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LearningPlanService {

    @Autowired
    private LearningPlanRepository planRepository;

    @Autowired
    private LearningModuleRepository moduleRepository;

    @Autowired
    private LearningProgressRepository progressRepository;

    @Autowired
    private ModuleEnrollmentRepository enrollmentRepository;

    @Transactional
    public LearningPlan generatePlan(
            Long userId,
            String currentLevel,
            String dailyAvailability,
            String preferredSchedule,
            List<String> selectedInterests,
            List<String> learningObjectives) {

        int estimatedWeeks = computeEstimatedWeeks(currentLevel, dailyAvailability);
        LocalDate startDate = LocalDate.now();
        LocalDate targetDate = startDate.plusWeeks(estimatedWeeks);

        String normalizedLevel = currentLevel != null ? currentLevel : "Absolute Beginner";
        String objectivesSummary = (learningObjectives != null && !learningObjectives.isEmpty())
                ? String.join(", ", learningObjectives)
                : "Understand AI from scratch";
        String interestsSummary = (selectedInterests != null && !selectedInterests.isEmpty())
                ? String.join(", ", selectedInterests)
                : "Artificial Intelligence Fundamentals";

        LearningPlan plan = LearningPlan.builder()
                .userId(userId)
                .title(buildPlanTitle(normalizedLevel))
                .description("Personalized 6-phase AI learning plan focused on " + objectivesSummary
                        + ". Paced for " + (dailyAvailability != null ? dailyAvailability : "1 hour")
                        + " (" + (preferredSchedule != null ? preferredSchedule : "Daily") + ").")
                .currentLevel(normalizedLevel)
                .dailyAvailability(dailyAvailability != null ? dailyAvailability : "1 hour")
                .preferredSchedule(preferredSchedule != null ? preferredSchedule : "Daily")
                .selectedInterests(interestsSummary)
                .startDate(startDate)
                .targetCompletionDate(targetDate)
                .status("ACTIVE")
                .build();

        LearningPlan savedPlan = planRepository.save(plan);

        // Initialize baseline progress entries for recommended active modules if not already tracked
        List<LearningModule> recommended = getRecommendedModules(userId, normalizedLevel, selectedInterests);
        for (LearningModule module : recommended) {
            if ("COMING_SOON".equalsIgnoreCase(module.getAccessType())) {
                continue;
            }
            if (progressRepository.findByUserIdAndModuleId(userId, module.getId()).isEmpty()) {
                progressRepository.save(LearningProgress.builder()
                        .userId(userId)
                        .module(module)
                        .status("NOT_STARTED")
                        .progressPercentage(0)
                        .lastAccessedAt(LocalDateTime.now())
                        .build());
            }
        }

        return savedPlan;
    }

    public List<LearningModule> getRecommendedModules(
            Long userId,
            String currentLevel,
            List<String> selectedInterests) {
        List<LearningModule> all = moduleRepository.findByActiveTrueOrderBySequenceOrderAsc();
        String levelLower = currentLevel != null ? currentLevel.toLowerCase() : "absolute beginner";

        // Absolute Beginners always start cleanly from Phase 1 in sequential order without skipping prerequisites
        if (levelLower.contains("absolute")) {
            return all.stream()
                    .filter(m -> m.getPhaseNumber() <= 4 || matchesInterests(m, selectedInterests))
                    .collect(Collectors.toList());
        }

        if (levelLower.contains("intermediate") || levelLower.contains("advanced")) {
            // Prioritize intermediate/advanced modules plus interest matches while keeping catalog order
            List<LearningModule> prioritized = all.stream()
                    .filter(m -> m.getPhaseNumber() >= 3 || matchesInterests(m, selectedInterests))
                    .collect(Collectors.toList());
            return prioritized.isEmpty() ? all : prioritized;
        }

        return all;
    }

    public boolean hasModuleAccess(Long userId, LearningModule module) {
        if (module == null) return false;
        String access = module.getAccessType() != null ? module.getAccessType().toUpperCase() : "FREE";
        if ("FREE".equals(access)) {
            return true;
        }
        if ("COMING_SOON".equals(access)) {
            return false;
        }
        if (userId == null || userId <= 0) {
            return false;
        }
        if (enrollmentRepository.existsByUserIdAndModuleId(userId, module.getId())) {
            return true;
        }
        List<ModuleEnrollment> enrollments = enrollmentRepository.findByUserId(userId);
        return enrollments.stream().anyMatch(e ->
                e.getModuleId() == null &&
                ("ALL".equalsIgnoreCase(e.getAccessTier()) || access.equalsIgnoreCase(e.getAccessTier()))
        );
    }

    private boolean matchesInterests(LearningModule module, List<String> selectedInterests) {
        if (selectedInterests == null || selectedInterests.isEmpty()) {
            return false;
        }
        Set<String> normalized = selectedInterests.stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
        String cat = module.getCategory() != null ? module.getCategory().toLowerCase() : "";
        String title = module.getTitle() != null ? module.getTitle().toLowerCase() : "";
        return normalized.stream().anyMatch(interest ->
                cat.contains(interest) || interest.contains(cat) || title.contains(interest)
        );
    }

    private int computeEstimatedWeeks(String currentLevel, String dailyAvailability) {
        int baseWeeks = 10;
        if (currentLevel != null && currentLevel.toLowerCase().contains("absolute")) {
            baseWeeks = 12;
        } else if (currentLevel != null && currentLevel.toLowerCase().contains("advanced")) {
            baseWeeks = 6;
        }
        if (dailyAvailability == null) return baseWeeks;
        String lower = dailyAvailability.toLowerCase();
        if (lower.contains("15")) return baseWeeks + 6;
        if (lower.contains("30")) return baseWeeks + 3;
        if (lower.contains("more than 2") || lower.contains("2 hour")) return Math.max(4, baseWeeks - 4);
        return baseWeeks;
    }

    private String buildPlanTitle(String currentLevel) {
        String lower = currentLevel.toLowerCase();
        if (lower.contains("absolute")) {
            return "Zero-to-Beginner 6-Phase AI Mastery Plan";
        }
        if (lower.contains("beginner")) {
            return "Beginner to AI Application Builder Plan";
        }
        if (lower.contains("intermediate")) {
            return "LLM, RAG & Agent Engineering Plan";
        }
        return "Production Multi-Agent & LLMOps Accelerator";
    }
}
