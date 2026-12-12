package com.ailearning.tracker.learningservice.controller;

import com.ailearning.tracker.learningservice.security.AuthenticatedUser;
import com.ailearning.tracker.learningservice.security.JwtUserResolver;
import com.ailearning.tracker.learningservice.service.MentorService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/mentor")
public class MentorController {

    private final MentorService mentorService;
    private final JwtUserResolver jwtUserResolver;

    public MentorController(MentorService mentorService, JwtUserResolver jwtUserResolver) {
        this.mentorService = mentorService;
        this.jwtUserResolver = jwtUserResolver;
    }

    @GetMapping("/status")
    public ResponseEntity<?> getStatus() {
        return ResponseEntity.ok(mentorService.getStatus());
    }

    @PostMapping("/chat")
    public ResponseEntity<?> chat(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        Long bodyUserId = payload != null && payload.get("userId") != null
                ? Long.valueOf(payload.get("userId").toString()) : null;
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, bodyUserId);

        Long conversationId = payload != null && payload.get("conversationId") != null
                ? Long.valueOf(payload.get("conversationId").toString()) : null;
        Long moduleId = payload != null && payload.get("moduleId") != null
                ? Long.valueOf(payload.get("moduleId").toString()) : null;
        String lessonTopic = payload != null && payload.get("lessonTopic") != null
                ? payload.get("lessonTopic").toString() : null;
        String actionType = payload != null && payload.get("actionType") != null
                ? payload.get("actionType").toString() : null;
        String programmingLanguage = payload != null && payload.get("programmingLanguage") != null
                ? payload.get("programmingLanguage").toString() : null;
        String message = payload != null && payload.get("message") != null
                ? payload.get("message").toString() : "";
        boolean regenerate = payload != null && Boolean.TRUE.equals(payload.get("regenerate"));

        String interactionMode = payload != null && payload.get("interactionMode") != null
                ? payload.get("interactionMode").toString() : null;
        String teachingMode = payload != null && payload.get("teachingMode") != null
                ? payload.get("teachingMode").toString() : null;
        String preferredLanguage = payload != null && payload.get("preferredLanguage") != null
                ? payload.get("preferredLanguage").toString() : null;
        String collection = payload != null && payload.get("ragCollection") != null
                ? payload.get("ragCollection").toString() : null;

        try {
            return ResponseEntity.ok(mentorService.chatAdvanced(
                    user.userId(), conversationId, moduleId, lessonTopic, actionType, programmingLanguage,
                    message, regenerate, interactionMode, teachingMode, preferredLanguage, collection));
        } catch (MentorService.RateLimitExceededException ex) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("message", ex.getMessage()));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("message", ex.getMessage()));
        }
    }

    @GetMapping("/conversations")
    public ResponseEntity<?> listConversations(
            HttpServletRequest request,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long moduleId,
            @RequestParam(required = false) String q) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, userId);
        return ResponseEntity.ok(mentorService.listConversations(user.userId(), moduleId, q));
    }

    @GetMapping("/conversations/{id}")
    public ResponseEntity<?> getConversation(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            return ResponseEntity.ok(mentorService.getConversation(user.userId(), id));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<?> deleteConversation(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            mentorService.deleteConversation(user.userId(), id);
            return ResponseEntity.ok(Map.of("message", "Conversation deleted."));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/feedback")
    public ResponseEntity<?> submitFeedback(HttpServletRequest request, @RequestBody Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        if (payload == null || payload.get("messageId") == null || payload.get("helpful") == null) {
            return ResponseEntity.badRequest().body(Map.of("message", "messageId and helpful are required."));
        }
        Long messageId = Long.valueOf(payload.get("messageId").toString());
        boolean helpful = Boolean.parseBoolean(payload.get("helpful").toString());
        String category = payload.get("feedbackCategory") != null ? payload.get("feedbackCategory").toString() : null;
        String comment = payload.get("comment") != null ? payload.get("comment").toString() : null;
        try {
            return ResponseEntity.ok(mentorService.submitFeedback(user.userId(), messageId, helpful, category, comment));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }
}
