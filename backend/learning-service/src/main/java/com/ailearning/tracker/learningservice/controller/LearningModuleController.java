package com.ailearning.tracker.learningservice.controller;

import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.model.LearningPlan;
import com.ailearning.tracker.learningservice.repository.LearningModuleRepository;
import com.ailearning.tracker.learningservice.repository.LearningPlanRepository;
import com.ailearning.tracker.learningservice.service.LearningPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/learning-modules")
public class LearningModuleController {

    @Autowired
    private LearningModuleRepository moduleRepository;

    @Autowired
    private LearningPlanRepository planRepository;

    @Autowired
    private LearningPlanService planService;

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> listModules(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String accessType) {
        List<LearningModule> modules = moduleRepository.findByActiveTrueOrderBySequenceOrderAsc();
        if (accessType != null && !accessType.isBlank() && !"ALL".equalsIgnoreCase(accessType)) {
            modules = modules.stream()
                    .filter(m -> accessType.equalsIgnoreCase(m.getAccessType()))
                    .collect(Collectors.toList());
        }
        List<Map<String, Object>> payload = modules.stream()
                .map(m -> toSummaryOrFullView(m, userId, false))
                .collect(Collectors.toList());
        return ResponseEntity.ok(payload);
    }

    @GetMapping("/recommended")
    public ResponseEntity<List<Map<String, Object>>> getRecommendedModules(
            @RequestParam Long userId,
            @RequestParam(required = false) String currentLevel,
            @RequestParam(required = false) String interests) {
        String level = currentLevel;
        List<String> interestList = null;

        Optional<LearningPlan> planOpt = planRepository.findTopByUserIdOrderByCreatedAtDesc(userId);
        if (planOpt.isPresent()) {
            if (level == null) level = planOpt.get().getCurrentLevel();
            if (interests == null && planOpt.get().getSelectedInterests() != null) {
                interests = planOpt.get().getSelectedInterests();
            }
        }
        if (interests != null && !interests.isBlank()) {
            interestList = Arrays.stream(interests.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());
        }

        List<LearningModule> recommended = planService.getRecommendedModules(userId, level, interestList);
        return ResponseEntity.ok(recommended.stream()
                .map(m -> toSummaryOrFullView(m, userId, false))
                .collect(Collectors.toList()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getModuleDetails(
            @PathVariable Long id,
            @RequestParam(required = false) Long userId) {
        Optional<LearningModule> moduleOpt = moduleRepository.findById(id);
        if (moduleOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        LearningModule module = moduleOpt.get();
        boolean unlocked = planService.hasModuleAccess(userId, module);
        if (!unlocked) {
            Map<String, Object> lockedResponse = toSummaryOrFullView(module, userId, false);
            lockedResponse.put("paymentRequired", !"COMING_SOON".equalsIgnoreCase(module.getAccessType()));
            lockedResponse.put("integrationNote",
                    "COMING_SOON".equalsIgnoreCase(module.getAccessType())
                            ? "This module is coming soon."
                            : "Payment gateway integration (e.g., Stripe / Razorpay) is required to unlock " + module.getAccessType() + " modules.");
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(lockedResponse);
        }
        return ResponseEntity.ok(toSummaryOrFullView(module, userId, true));
    }

    private Map<String, Object> toSummaryOrFullView(LearningModule module, Long userId, boolean forceFull) {
        boolean unlocked = planService.hasModuleAccess(userId, module);
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", module.getId());
        map.put("phaseNumber", module.getPhaseNumber());
        map.put("phaseName", module.getPhaseName());
        map.put("title", module.getTitle());
        map.put("description", module.getDescription());
        map.put("category", module.getCategory());
        map.put("subtopics", module.getSubtopics());
        map.put("difficultyLevel", module.getDifficultyLevel());
        map.put("accessType", module.getAccessType());
        map.put("estimatedDuration", module.getEstimatedDuration());
        map.put("durationHours", module.getDurationHours());
        map.put("prerequisites", module.getPrerequisites());
        map.put("learningObjectives", module.getLearningObjectives());
        map.put("sequenceOrder", module.getSequenceOrder());
        map.put("active", module.getActive());
        map.put("unlocked", unlocked);

        // Only expose full instructional content if user is entitled (FREE or enrolled)
        if (unlocked || forceFull) {
            map.put("readingMaterial", module.getReadingMaterial());
            map.put("markdownContent", module.getMarkdownContent());
            map.put("practicalExercises", module.getPracticalExercises());
            map.put("handsOnAssignments", module.getHandsOnAssignments());
            map.put("miniProject", module.getMiniProject());
            map.put("assessmentSummary", module.getAssessmentSummary());
        }
        return map;
    }
}
