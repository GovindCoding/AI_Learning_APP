package com.ailearning.tracker.learningservice;

import com.ailearning.tracker.learningservice.model.DailyLearningTask;
import com.ailearning.tracker.learningservice.model.DailyLog;
import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.model.LearningPlan;
import com.ailearning.tracker.learningservice.model.LearningProgress;
import com.ailearning.tracker.learningservice.repository.*;
import com.ailearning.tracker.learningservice.service.DailyTaskSchedulerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class DailyTaskSchedulerServiceTest {

    private final List<DailyLearningTask> storedTasks = new ArrayList<>();
    private final List<LearningModule> modules = new ArrayList<>();
    private final List<LearningProgress> progressList = new ArrayList<>();
    private final List<DailyLog> dailyLogs = new ArrayList<>();
    private final AtomicLong seqId = new AtomicLong(1);
    private DailyTaskSchedulerService service;

    @BeforeEach
    void setUp() {
        modules.clear();
        storedTasks.clear();
        progressList.clear();
        dailyLogs.clear();

        modules.add(LearningModule.builder()
                .id(1L).phaseNumber(1).phaseName("Phase 1: AI Fundamentals")
                .title("What is Artificial Intelligence?").description("Intro")
                .category("AI Fundamentals").subtopics("AI Basics, History of AI")
                .difficultyLevel("ABSOLUTE_BEGINNER").accessType("FREE")
                .estimatedDuration("2 hours").durationHours(2.0).sequenceOrder(1).active(true)
                .practicalExercises("Identify 3 AI tools you use daily").build());
        modules.add(LearningModule.builder()
                .id(2L).phaseNumber(2).phaseName("Phase 2: Generative AI")
                .title("Introduction to LLMs").description("LLMs")
                .category("Generative AI").subtopics("Tokens, Context Window")
                .difficultyLevel("BEGINNER").accessType("FREE").prerequisites("Phase 1")
                .estimatedDuration("3 hours").durationHours(3.0).sequenceOrder(2).active(true).build());

        DailyLearningTaskRepository taskRepo = proxy(DailyLearningTaskRepository.class, (method, args) -> switch (method) {
            case "save" -> saveTask((DailyLearningTask) args[0]);
            case "saveAll" -> {
                List<DailyLearningTask> out = new ArrayList<>();
                for (Object item : (Iterable<?>) args[0]) out.add(saveTask((DailyLearningTask) item));
                yield out;
            }
            case "findById" -> storedTasks.stream().filter(t -> t.getId().equals(args[0])).findFirst();
            case "findByUserIdOrderByScheduledDateAscSequenceOrderAsc" -> storedTasks.stream()
                    .filter(t -> t.getUserId().equals(args[0]))
                    .sorted(Comparator.comparing(DailyLearningTask::getScheduledDate).thenComparing(DailyLearningTask::getSequenceOrder))
                    .toList();
            case "findByUserIdAndScheduledDateOrderBySequenceOrderAsc" -> storedTasks.stream()
                    .filter(t -> t.getUserId().equals(args[0]) && t.getScheduledDate().equals(args[1]))
                    .toList();
            case "findByUserIdAndScheduledDateAfterOrderByScheduledDateAscSequenceOrderAsc" -> storedTasks.stream()
                    .filter(t -> t.getUserId().equals(args[0]) && t.getScheduledDate().isAfter((LocalDate) args[1]))
                    .toList();
            case "findByUserIdAndStatusOrderByCompletedAtDesc" -> storedTasks.stream()
                    .filter(t -> t.getUserId().equals(args[0]) && args[1].equals(t.getStatus()))
                    .toList();
            case "findByUserIdAndScheduledDateBeforeAndStatusNot" -> storedTasks.stream()
                    .filter(t -> t.getUserId().equals(args[0]) && t.getScheduledDate().isBefore((LocalDate) args[1])
                            && !args[2].equals(t.getStatus()))
                    .toList();
            case "findByUserIdAndModuleIdOrderBySequenceOrderAsc" -> storedTasks.stream()
                    .filter(t -> t.getUserId().equals(args[0]) && t.getModule().getId().equals(args[1]))
                    .toList();
            case "deleteByUserIdAndStatusIn" -> {
                @SuppressWarnings("unchecked") List<String> statuses = (List<String>) args[1];
                storedTasks.removeIf(t -> t.getUserId().equals(args[0]) && statuses.contains(t.getStatus()));
                yield null;
            }
            default -> null;
        });

        LearningModuleRepository moduleRepo = proxy(LearningModuleRepository.class, (method, args) -> switch (method) {
            case "findByActiveTrueOrderBySequenceOrderAsc" -> modules;
            default -> List.of();
        });

        LearningPlanRepository planRepo = proxy(LearningPlanRepository.class, (method, args) -> switch (method) {
            case "findTopByUserIdOrderByCreatedAtDesc" -> Optional.of(LearningPlan.builder()
                    .id(1L).userId((Long) args[0]).title("Beginner Plan").currentLevel("Absolute Beginner")
                    .dailyAvailability("30 minutes").preferredSchedule("Daily").build());
            case "save" -> args[0];
            default -> Optional.empty();
        });

        LearningProgressRepository progressRepo = proxy(LearningProgressRepository.class, (method, args) -> switch (method) {
            case "findByUserIdAndModuleId" -> progressList.stream()
                    .filter(p -> p.getUserId().equals(args[0]) && p.getModule().getId().equals(args[1]))
                    .findFirst();
            case "save" -> {
                LearningProgress p = (LearningProgress) args[0];
                if (p.getId() == null) p.setId(seqId.getAndIncrement());
                progressList.removeIf(x -> x.getId().equals(p.getId()));
                progressList.add(p);
                yield p;
            }
            default -> List.of();
        });

        DailyLogRepository logRepo = proxy(DailyLogRepository.class, (method, args) -> switch (method) {
            case "findByUserIdAndLogDate" -> dailyLogs.stream()
                    .filter(l -> l.getUserId().equals(args[0]) && l.getLogDate().equals(args[1]))
                    .findFirst();
            case "findByUserIdAndLogDateBetween" -> dailyLogs.stream()
                    .filter(l -> l.getUserId().equals(args[0]))
                    .toList();
            case "save" -> {
                DailyLog l = (DailyLog) args[0];
                if (l.getId() == null) l.setId(seqId.getAndIncrement());
                dailyLogs.removeIf(x -> x.getId().equals(l.getId()));
                dailyLogs.add(l);
                yield l;
            }
            default -> List.of();
        });

        service = new DailyTaskSchedulerService(taskRepo, moduleRepo, planRepo, progressRepo, logRepo);
    }

    private DailyLearningTask saveTask(DailyLearningTask task) {
        if (task.getId() == null) task.setId(seqId.getAndIncrement());
        storedTasks.removeIf(t -> t.getId().equals(task.getId()));
        storedTasks.add(task);
        return task;
    }

    @Test
    void generatesTasksRespectingAvailabilityAndWeekdaysSchedule() {
        List<DailyLearningTask> generated = service.generateSchedule(10L, "Absolute Beginner", "30 minutes", "Weekdays", true);
        assertFalse(generated.isEmpty());
        for (DailyLearningTask t : generated) {
            DayOfWeek dow = t.getScheduledDate().getDayOfWeek();
            assertNotEquals(DayOfWeek.SATURDAY, dow);
            assertNotEquals(DayOfWeek.SUNDAY, dow);
            assertTrue(t.getEstimatedDurationMinutes() <= 30);
        }
        assertEquals(1, generated.get(0).getModule().getPhaseNumber());
    }

    @Test
    void startTaskDoesNotAutoCompleteAndCompleteSyncsProgressAndStreak() {
        List<DailyLearningTask> generated = service.generateSchedule(10L, "Absolute Beginner", "30 minutes", "Daily", true);
        DailyLearningTask first = generated.get(0);

        DailyLearningTask started = service.startTask(10L, first.getId());
        assertEquals("IN_PROGRESS", started.getStatus());
        assertNull(started.getCompletedAt());

        DailyLearningTask completed = service.completeTask(10L, first.getId());
        assertEquals("COMPLETED", completed.getStatus());
        assertNotNull(completed.getCompletedAt());
        assertFalse(progressList.isEmpty());
        assertFalse(dailyLogs.isEmpty());

        Map<String, Object> summary = service.getSummary(10L);
        assertEquals(1, ((Number) summary.get("currentStreak")).intValue());
    }

    @Test
    void reschedulesOverdueTasksAndBlocksCrossUserAccess() {
        DailyLearningTask overdue = saveTask(DailyLearningTask.builder()
                .userId(10L).module(modules.get(0)).lessonId("OLD-1").title("Past Topic")
                .taskType("CONCEPT_STUDY").estimatedDurationMinutes(15)
                .scheduledDate(LocalDate.now().minusDays(2)).status("PENDING").sequenceOrder(1).build());

        List<DailyLearningTask> moved = service.rescheduleUnfinishedOverdue(10L);
        assertEquals(1, moved.size());
        assertEquals("RESCHEDULED", moved.get(0).getStatus());
        assertFalse(moved.get(0).getScheduledDate().isBefore(LocalDate.now()));

        assertThrows(SecurityException.class, () -> service.completeTask(99L, overdue.getId()));
    }

    @SuppressWarnings("unchecked")
    private <T> T proxy(Class<T> iface, RepoHandler handler) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface},
                (proxyObj, method, args) -> handler.handle(method.getName(), args));
    }

    @FunctionalInterface
    private interface RepoHandler {
        Object handle(String methodName, Object[] args);
    }
}
