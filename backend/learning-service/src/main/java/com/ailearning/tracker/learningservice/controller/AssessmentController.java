package com.ailearning.tracker.learningservice.controller;

import com.ailearning.tracker.learningservice.security.AuthenticatedUser;
import com.ailearning.tracker.learningservice.security.JwtUserResolver;
import com.ailearning.tracker.learningservice.service.AssessmentService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/assessments")
public class AssessmentController {

    private final AssessmentService assessmentService;
    private final JwtUserResolver jwtUserResolver;

    public AssessmentController(AssessmentService assessmentService, JwtUserResolver jwtUserResolver) {
        this.assessmentService = assessmentService;
        this.jwtUserResolver = jwtUserResolver;
    }

    @GetMapping
    public ResponseEntity<?> getAllAssessments() {
        return ResponseEntity.ok(assessmentService.getAllAssessments());
    }

    @GetMapping("/module/{moduleId}")
    public ResponseEntity<?> getByModule(@PathVariable Long moduleId) {
        return ResponseEntity.ok(assessmentService.getAssessmentsForModule(moduleId));
    }

    @GetMapping("/{id}/questions")
    public ResponseEntity<?> getQuestions(HttpServletRequest request, @PathVariable Long id) {
        jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            return ResponseEntity.ok(assessmentService.getQuestionsForLearner(id));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/{id}/submit")
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> submitAssessment(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody Map<String, Object> payload) {
        Long bodyUserId = payload != null && payload.get("userId") != null
                ? Long.valueOf(payload.get("userId").toString()) : null;
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, bodyUserId);

        Map<Long, String> answers = new LinkedHashMap<>();
        if (payload != null && payload.get("answers") instanceof Map<?, ?> rawAnswers) {
            for (Map.Entry<?, ?> entry : rawAnswers.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    answers.put(Long.valueOf(entry.getKey().toString()), entry.getValue().toString());
                }
            }
        }
        int timeTakenSeconds = payload != null && payload.get("timeTakenSeconds") != null
                ? Integer.parseInt(payload.get("timeTakenSeconds").toString()) : 0;

        try {
            return ResponseEntity.ok(assessmentService.submitAssessment(user.userId(), id, answers, timeTakenSeconds));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/attempts/{id}/result")
    public ResponseEntity<?> getAttemptResult(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            return ResponseEntity.ok(assessmentService.getAttemptResult(user.userId(), id));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/history")
    public ResponseEntity<?> getHistory(HttpServletRequest request, @RequestParam(required = false) Long userId) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, userId);
        return ResponseEntity.ok(assessmentService.getHistory(user.userId()));
    }

    @GetMapping("/recommendations")
    public ResponseEntity<?> getRecommendations(HttpServletRequest request, @RequestParam(required = false) Long userId) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, userId);
        return ResponseEntity.ok(assessmentService.getRecommendations(user.userId()));
    }

    @PutMapping("/recommendations/{id}/status")
    public ResponseEntity<?> updateRecommendationStatus(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody Map<String, String> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        String status = payload != null && payload.get("status") != null ? payload.get("status") : "COMPLETED";
        try {
            return ResponseEntity.ok(assessmentService.updateRecommendationStatus(user.userId(), id, status));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/{id}/draft-questions")
    public ResponseEntity<?> getDraftQuestions(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        if (!user.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin role required."));
        }
        return ResponseEntity.ok(assessmentService.getDraftQuestionsForAdmin(id));
    }

    @PostMapping("/{id}/generate-questions")
    public ResponseEntity<?> generateDraftQuestions(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        if (!user.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin role required."));
        }
        String topic = payload != null && payload.get("topic") != null ? payload.get("topic").toString() : null;
        String difficulty = payload != null && payload.get("difficulty") != null ? payload.get("difficulty").toString() : null;
        int count = payload != null && payload.get("count") != null ? Integer.parseInt(payload.get("count").toString()) : 3;
        return ResponseEntity.ok(assessmentService.generateAiDraftQuestions(id, topic, difficulty, count));
    }

    @PutMapping("/questions/{questionId}/publish")
    public ResponseEntity<?> publishQuestion(
            HttpServletRequest request,
            @PathVariable Long questionId,
            @RequestBody(required = false) Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        if (!user.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Admin role required."));
        }
        boolean approve = payload == null || !Boolean.FALSE.equals(payload.get("approve"));
        return ResponseEntity.ok(assessmentService.publishQuestion(questionId, approve));
    }
}
