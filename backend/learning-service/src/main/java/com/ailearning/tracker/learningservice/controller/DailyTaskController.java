package com.ailearning.tracker.learningservice.controller;

import com.ailearning.tracker.learningservice.model.DailyLearningTask;
import com.ailearning.tracker.learningservice.security.AuthenticatedUser;
import com.ailearning.tracker.learningservice.security.JwtUserResolver;
import com.ailearning.tracker.learningservice.service.DailyTaskSchedulerService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/daily-tasks")
public class DailyTaskController {

    private final DailyTaskSchedulerService schedulerService;
    private final JwtUserResolver jwtUserResolver;

    public DailyTaskController(DailyTaskSchedulerService schedulerService, JwtUserResolver jwtUserResolver) {
        this.schedulerService = schedulerService;
        this.jwtUserResolver = jwtUserResolver;
    }

    @GetMapping("/today")
    public ResponseEntity<?> getTodayTasks(
            HttpServletRequest request,
            @RequestParam(required = false) Long userId) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, userId);
        return ResponseEntity.ok(schedulerService.getTodayTasks(user.userId()));
    }

    @GetMapping("/upcoming")
    public ResponseEntity<?> getUpcomingTasks(
            HttpServletRequest request,
            @RequestParam(required = false) Long userId) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, userId);
        return ResponseEntity.ok(schedulerService.getUpcomingTasks(user.userId()));
    }

    @GetMapping("/history")
    public ResponseEntity<?> getHistoryTasks(
            HttpServletRequest request,
            @RequestParam(required = false) Long userId) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, userId);
        return ResponseEntity.ok(schedulerService.getHistoryTasks(user.userId()));
    }

    @GetMapping("/summary")
    public ResponseEntity<?> getSummary(
            HttpServletRequest request,
            @RequestParam(required = false) Long userId) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, userId);
        return ResponseEntity.ok(schedulerService.getSummary(user.userId()));
    }

    @PostMapping("/generate")
    public ResponseEntity<?> generateTasks(
            HttpServletRequest request,
            @RequestBody(required = false) Map<String, Object> payload) {
        Long bodyUserId = payload != null && payload.get("userId") != null
                ? Long.valueOf(payload.get("userId").toString())
                : null;
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, bodyUserId);

        String currentLevel = payload != null && payload.get("currentLevel") != null
                ? payload.get("currentLevel").toString() : null;
        String dailyAvailability = payload != null && payload.get("dailyAvailability") != null
                ? payload.get("dailyAvailability").toString() : null;
        String preferredSchedule = payload != null && payload.get("preferredSchedule") != null
                ? payload.get("preferredSchedule").toString() : null;
        boolean replacePending = payload == null || !Boolean.FALSE.equals(payload.get("replacePending"));

        List<DailyLearningTask> generated = schedulerService.generateSchedule(
                user.userId(), currentLevel, dailyAvailability, preferredSchedule, replacePending);
        return ResponseEntity.ok(Map.of(
                "tasksCreated", generated.size(),
                "today", schedulerService.getTodayTasks(user.userId()),
                "upcoming", schedulerService.getUpcomingTasks(user.userId()),
                "summary", schedulerService.getSummary(user.userId())
        ));
    }

    @PutMapping("/{id}/start")
    public ResponseEntity<?> startTask(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            return ResponseEntity.ok(schedulerService.startTask(user.userId(), id));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PutMapping("/{id}/pause")
    public ResponseEntity<?> pauseTask(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            return ResponseEntity.ok(schedulerService.pauseTask(user.userId(), id));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PutMapping("/{id}/complete")
    public ResponseEntity<?> completeTask(HttpServletRequest request, @PathVariable Long id) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        try {
            return ResponseEntity.ok(Map.of(
                    "task", schedulerService.completeTask(user.userId(), id),
                    "summary", schedulerService.getSummary(user.userId())
            ));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PutMapping("/{id}/reschedule")
    public ResponseEntity<?> rescheduleTask(
            HttpServletRequest request,
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, Object> payload) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        LocalDate requestedDate = payload != null && payload.get("scheduledDate") != null
                ? LocalDate.parse(payload.get("scheduledDate").toString())
                : null;
        try {
            return ResponseEntity.ok(schedulerService.rescheduleTask(user.userId(), id, requestedDate));
        } catch (SecurityException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/reschedule-overdue")
    public ResponseEntity<?> rescheduleOverdue(HttpServletRequest request) {
        AuthenticatedUser user = jwtUserResolver.requireAuthenticatedUser(request, null);
        List<DailyLearningTask> moved = schedulerService.rescheduleUnfinishedOverdue(user.userId());
        return ResponseEntity.ok(Map.of(
                "rescheduledCount", moved.size(),
                "today", schedulerService.getTodayTasks(user.userId()),
                "upcoming", schedulerService.getUpcomingTasks(user.userId()),
                "summary", schedulerService.getSummary(user.userId())
        ));
    }
}
