package com.ailearning.tracker.learningservice.controller;

import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.model.LearningProgress;
import com.ailearning.tracker.learningservice.repository.LearningModuleRepository;
import com.ailearning.tracker.learningservice.repository.LearningProgressRepository;
import com.ailearning.tracker.learningservice.service.LearningPlanService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/learning-progress")
public class LearningProgressController {

    @Autowired
    private LearningProgressRepository progressRepository;

    @Autowired
    private LearningModuleRepository moduleRepository;

    @Autowired
    private LearningPlanService planService;

    @PostMapping
    public ResponseEntity<?> upsertProgress(@RequestBody Map<String, Object> payload) {
        if (payload.get("userId") == null || payload.get("moduleId") == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "userId and moduleId are required."));
        }
        Long userId = Long.valueOf(payload.get("userId").toString());
        Long moduleId = Long.valueOf(payload.get("moduleId").toString());

        Optional<LearningModule> moduleOpt = moduleRepository.findById(moduleId);
        if (moduleOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        LearningModule module = moduleOpt.get();
        if (!planService.hasModuleAccess(userId, module)) {
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                    "message", "Enrollment or payment gateway integration is required to access this module.",
                    "paymentRequired", true
            ));
        }

        String status = payload.get("status") != null ? payload.get("status").toString() : "IN_PROGRESS";
        int pct = payload.get("progressPercentage") != null
                ? Integer.parseInt(payload.get("progressPercentage").toString())
                : ("COMPLETED".equalsIgnoreCase(status) ? 100 : 25);

        LearningProgress progress = progressRepository.findByUserIdAndModuleId(userId, moduleId)
                .orElseGet(() -> LearningProgress.builder()
                        .userId(userId)
                        .module(module)
                        .startedAt(LocalDateTime.now())
                        .build());

        applyProgressUpdate(progress, status, pct);
        return ResponseEntity.ok(progressRepository.save(progress));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateProgress(@PathVariable Long id, @RequestBody Map<String, Object> payload) {
        Optional<LearningProgress> progressOpt = progressRepository.findById(id);
        if (progressOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        LearningProgress progress = progressOpt.get();
        if (!planService.hasModuleAccess(progress.getUserId(), progress.getModule())) {
            return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                    "message", "Enrollment is required to update this module.",
                    "paymentRequired", true
            ));
        }
        String status = payload.get("status") != null ? payload.get("status").toString() : progress.getStatus();
        int pct = payload.get("progressPercentage") != null
                ? Integer.parseInt(payload.get("progressPercentage").toString())
                : progress.getProgressPercentage();

        applyProgressUpdate(progress, status, pct);
        return ResponseEntity.ok(progressRepository.save(progress));
    }

    @GetMapping("/me")
    public ResponseEntity<?> getMyProgress(@RequestParam Long userId) {
        List<LearningProgress> items = progressRepository.findByUserIdOrderByLastAccessedAtDesc(userId);
        long total = moduleRepository.findByActiveTrueOrderBySequenceOrderAsc().size();
        long completed = items.stream().filter(p -> "COMPLETED".equalsIgnoreCase(p.getStatus())).count();
        int overallPct = total > 0 ? (int) Math.round((completed * 100.0) / total) : 0;

        return ResponseEntity.ok(Map.of(
                "items", items,
                "totalModules", total,
                "completedModules", completed,
                "progressPercentage", overallPct
        ));
    }

    private void applyProgressUpdate(LearningProgress progress, String status, int pct) {
        progress.setStatus(status.toUpperCase());
        progress.setProgressPercentage(Math.max(0, Math.min(100, pct)));
        progress.setLastAccessedAt(LocalDateTime.now());
        if (progress.getStartedAt() == null && !"NOT_STARTED".equalsIgnoreCase(status)) {
            progress.setStartedAt(LocalDateTime.now());
        }
        if ("COMPLETED".equalsIgnoreCase(status)) {
            progress.setProgressPercentage(100);
            if (progress.getCompletedAt() == null) {
                progress.setCompletedAt(LocalDateTime.now());
            }
        }
    }
}
