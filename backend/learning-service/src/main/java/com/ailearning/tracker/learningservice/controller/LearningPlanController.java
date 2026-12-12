package com.ailearning.tracker.learningservice.controller;

import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.model.LearningPlan;
import com.ailearning.tracker.learningservice.repository.LearningPlanRepository;
import com.ailearning.tracker.learningservice.service.DailyTaskSchedulerService;
import com.ailearning.tracker.learningservice.service.LearningPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/learning-plans")
public class LearningPlanController {

    @Autowired
    private LearningPlanService planService;

    @Autowired
    private LearningPlanRepository planRepository;

    @Autowired(required = false)
    private DailyTaskSchedulerService dailyTaskSchedulerService;

    @PostMapping("/generate")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> generatePlan(@RequestBody Map<String, Object> payload) {
        if (payload.get("userId") == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "userId is required."));
        }
        Long userId = Long.valueOf(payload.get("userId").toString());
        String currentLevel = payload.get("currentLevel") != null
                ? payload.get("currentLevel").toString()
                : "Absolute Beginner";
        String dailyAvailability = payload.get("dailyAvailability") != null
                ? payload.get("dailyAvailability").toString()
                : "1 hour";
        String preferredSchedule = payload.get("preferredSchedule") != null
                ? payload.get("preferredSchedule").toString()
                : "Daily";
        List<String> selectedInterests = payload.get("selectedInterests") instanceof List<?>
                ? ((List<?>) payload.get("selectedInterests")).stream().map(Object::toString).collect(Collectors.toList())
                : List.of();
        List<String> learningObjectives = payload.get("learningObjectives") instanceof List<?>
                ? ((List<?>) payload.get("learningObjectives")).stream().map(Object::toString).collect(Collectors.toList())
                : List.of();

        LearningPlan plan = planService.generatePlan(
                userId, currentLevel, dailyAvailability, preferredSchedule, selectedInterests, learningObjectives);
        List<LearningModule> recommended = planService.getRecommendedModules(userId, currentLevel, selectedInterests);

        if (dailyTaskSchedulerService != null) {
            dailyTaskSchedulerService.generateSchedule(
                    userId, currentLevel, dailyAvailability, preferredSchedule, false);
        }

        return ResponseEntity.ok(Map.of(
                "plan", plan,
                "modules", recommended
        ));
    }

    @GetMapping("/me")
    public ResponseEntity<?> getMyPlan(@RequestParam Long userId) {
        Optional<LearningPlan> planOpt = planRepository.findTopByUserIdOrderByCreatedAtDesc(userId);
        if (planOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        LearningPlan plan = planOpt.get();
        List<String> interests = plan.getSelectedInterests() != null
                ? Arrays.stream(plan.getSelectedInterests().split(",")).map(String::trim).collect(Collectors.toList())
                : List.of();
        List<LearningModule> recommended = planService.getRecommendedModules(userId, plan.getCurrentLevel(), interests);
        return ResponseEntity.ok(Map.of(
                "plan", plan,
                "modules", recommended
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getPlanById(@PathVariable Long id) {
        return planRepository.findById(id)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
