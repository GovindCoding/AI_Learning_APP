package com.ailearning.tracker.learningservice.service;

import com.ailearning.tracker.learningservice.model.DailyLearningTask;
import com.ailearning.tracker.learningservice.model.DailyLog;
import com.ailearning.tracker.learningservice.model.LearningModule;
import com.ailearning.tracker.learningservice.model.LearningPlan;
import com.ailearning.tracker.learningservice.model.LearningProgress;
import com.ailearning.tracker.learningservice.repository.DailyLearningTaskRepository;
import com.ailearning.tracker.learningservice.repository.DailyLogRepository;
import com.ailearning.tracker.learningservice.repository.LearningModuleRepository;
import com.ailearning.tracker.learningservice.repository.LearningPlanRepository;
import com.ailearning.tracker.learningservice.repository.LearningProgressRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DailyTaskSchedulerService {

    private final DailyLearningTaskRepository taskRepository;
    private final LearningModuleRepository moduleRepository;
    private final LearningPlanRepository planRepository;
    private final LearningProgressRepository progressRepository;
    private final DailyLogRepository dailyLogRepository;

    @Autowired(required = false)
    private LearnerKnowledgeService learnerKnowledgeService;

    public DailyTaskSchedulerService(
            DailyLearningTaskRepository taskRepository,
            LearningModuleRepository moduleRepository,
            LearningPlanRepository planRepository,
            LearningProgressRepository progressRepository,
            DailyLogRepository dailyLogRepository) {
        this.taskRepository = taskRepository;
        this.moduleRepository = moduleRepository;
        this.planRepository = planRepository;
        this.progressRepository = progressRepository;
        this.dailyLogRepository = dailyLogRepository;
    }

    public int parseDailyMinutes(String dailyAvailability) {
        if (dailyAvailability == null || dailyAvailability.isBlank()) {
            return 30;
        }
        String norm = dailyAvailability.toLowerCase();
        if (norm.contains("15")) return 15;
        if (norm.contains("30")) return 30;
        if (norm.contains("more") || norm.contains("3") || norm.contains("150")) return 150;
        if (norm.contains("2 hour") || norm.contains("120")) return 120;
        if (norm.contains("1 hour") || norm.contains("60")) return 60;
        return 30;
    }

    @Transactional
    public List<DailyLearningTask> generateSchedule(
            Long userId,
            String currentLevel,
            String dailyAvailability,
            String preferredSchedule,
            boolean replacePending) {

        LearningPlan activePlan = planRepository.findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);
        String effectiveLevel = currentLevel != null && !currentLevel.isBlank()
                ? currentLevel
                : (activePlan != null && activePlan.getCurrentLevel() != null ? activePlan.getCurrentLevel() : "Absolute Beginner");
        String effectiveAvailability = dailyAvailability != null && !dailyAvailability.isBlank()
                ? dailyAvailability
                : (activePlan != null && activePlan.getDailyAvailability() != null ? activePlan.getDailyAvailability() : "30 minutes");
        String effectiveSchedule = preferredSchedule != null && !preferredSchedule.isBlank()
                ? preferredSchedule
                : (activePlan != null && activePlan.getPreferredSchedule() != null ? activePlan.getPreferredSchedule() : "Daily");

        if (activePlan != null && dailyAvailability != null && !dailyAvailability.isBlank()) {
            activePlan.setDailyAvailability(dailyAvailability);
            if (preferredSchedule != null && !preferredSchedule.isBlank()) {
                activePlan.setPreferredSchedule(preferredSchedule);
            }
            planRepository.save(activePlan);
        }

        if (replacePending) {
            taskRepository.deleteByUserIdAndStatusIn(userId, List.of("PENDING", "RESCHEDULED"));
        }

        List<DailyLearningTask> existingTasks = taskRepository.findByUserIdOrderByScheduledDateAscSequenceOrderAsc(userId);
        Set<String> existingLessonIds = existingTasks.stream()
                .map(DailyLearningTask::getLessonId)
                .filter(id -> id != null && !id.isBlank())
                .collect(Collectors.toSet());

        int dailyBudgetMinutes = parseDailyMinutes(effectiveAvailability);
        List<LearningModule> modules = selectOrderedModules(effectiveLevel);

        LocalDate cursorDate = firstValidScheduleDate(LocalDate.now(), effectiveSchedule);
        int usedMinutesOnCursorDate = 0;
        int sequence = existingTasks.size() + 1;
        List<DailyLearningTask> created = new ArrayList<>();

        for (LearningModule module : modules) {
            List<TaskBlueprint> blueprints = buildBlueprintsForModule(module, dailyBudgetMinutes);
            for (TaskBlueprint bp : blueprints) {
                if (existingLessonIds.contains(bp.lessonId)) {
                    continue;
                }
                if (usedMinutesOnCursorDate > 0 && usedMinutesOnCursorDate + bp.durationMinutes > dailyBudgetMinutes) {
                    cursorDate = nextValidScheduleDate(cursorDate, effectiveSchedule);
                    usedMinutesOnCursorDate = 0;
                }
                DailyLearningTask task = DailyLearningTask.builder()
                        .userId(userId)
                        .module(module)
                        .lessonId(bp.lessonId)
                        .title(bp.title)
                        .description(bp.description)
                        .learningObjective(bp.objective)
                        .taskType(bp.taskType)
                        .difficultyLevel(module.getDifficultyLevel())
                        .estimatedDurationMinutes(bp.durationMinutes)
                        .prerequisites(module.getPrerequisites())
                        .learningResources(bp.resources)
                        .completionCriteria(bp.completionCriteria)
                        .scheduledDate(cursorDate)
                        .status("PENDING")
                        .sequenceOrder(sequence++)
                        .build();
                created.add(task);
                usedMinutesOnCursorDate += bp.durationMinutes;
                if (usedMinutesOnCursorDate >= dailyBudgetMinutes) {
                    cursorDate = nextValidScheduleDate(cursorDate, effectiveSchedule);
                    usedMinutesOnCursorDate = 0;
                }
            }
        }

        return created.isEmpty() ? List.of() : taskRepository.saveAll(created);
    }

    public List<DailyLearningTask> getTodayTasks(Long userId) {
        LocalDate today = LocalDate.now();
        List<DailyLearningTask> todayTasks = taskRepository.findByUserIdAndScheduledDateOrderBySequenceOrderAsc(userId, today);
        if (todayTasks.isEmpty()) {
            List<DailyLearningTask> all = taskRepository.findByUserIdOrderByScheduledDateAscSequenceOrderAsc(userId);
            if (all.isEmpty()) {
                generateSchedule(userId, null, null, null, false);
                return taskRepository.findByUserIdAndScheduledDateOrderBySequenceOrderAsc(userId, today);
            }
        }
        return todayTasks;
    }

    public List<DailyLearningTask> getUpcomingTasks(Long userId) {
        return taskRepository.findByUserIdAndScheduledDateAfterOrderByScheduledDateAscSequenceOrderAsc(userId, LocalDate.now());
    }

    public List<DailyLearningTask> getHistoryTasks(Long userId) {
        return taskRepository.findByUserIdAndStatusOrderByCompletedAtDesc(userId, "COMPLETED");
    }

    public DailyLearningTask getTaskOwnedByUser(Long userId, Long taskId) {
        DailyLearningTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("Task not found: " + taskId));
        if (!task.getUserId().equals(userId)) {
            throw new SecurityException("Access denied: task belongs to another user.");
        }
        return task;
    }

    @Transactional
    public DailyLearningTask startTask(Long userId, Long taskId) {
        DailyLearningTask task = getTaskOwnedByUser(userId, taskId);
        // Never auto-complete simply by opening/starting a task
        if (!"COMPLETED".equalsIgnoreCase(task.getStatus())) {
            task.setStatus("IN_PROGRESS");
            if (task.getStartedAt() == null) {
                task.setStartedAt(LocalDateTime.now());
            }
            if (learnerKnowledgeService != null && task.getModule() != null) {
                learnerKnowledgeService.markIntroduced(userId, task.getModule().getTitle(), "Started task: " + task.getTitle());
            }
            return taskRepository.save(task);
        }
        return task;
    }

    @Transactional
    public DailyLearningTask pauseTask(Long userId, Long taskId) {
        DailyLearningTask task = getTaskOwnedByUser(userId, taskId);
        if (!"COMPLETED".equalsIgnoreCase(task.getStatus())) {
            task.setStatus("PAUSED");
            return taskRepository.save(task);
        }
        return task;
    }

    @Transactional
    public DailyLearningTask completeTask(Long userId, Long taskId) {
        DailyLearningTask task = getTaskOwnedByUser(userId, taskId);
        if (!"COMPLETED".equalsIgnoreCase(task.getStatus())) {
            if (task.getStartedAt() == null) {
                task.setStartedAt(LocalDateTime.now());
            }
            task.setStatus("COMPLETED");
            task.setCompletedAt(LocalDateTime.now());
            task = taskRepository.save(task);

            syncModuleProgressAndDailyLog(userId, task);
            if (learnerKnowledgeService != null && task.getModule() != null
                    && Set.of("EXERCISE", "MINI_PROJECT", "WRITE_CODE").contains(task.getTaskType())) {
                learnerKnowledgeService.recordVerifiedEvidence(
                        userId, task.getModule().getTitle(), "PRACTICAL_EXERCISE", 75.0,
                        "Completed practical task: " + task.getTitle());
            }
        }
        return task;
    }

    @Transactional
    public DailyLearningTask rescheduleTask(Long userId, Long taskId, LocalDate requestedDate) {
        DailyLearningTask task = getTaskOwnedByUser(userId, taskId);
        if ("COMPLETED".equalsIgnoreCase(task.getStatus())) {
            return task;
        }
        LearningPlan activePlan = planRepository.findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);
        String schedulePref = activePlan != null ? activePlan.getPreferredSchedule() : "Daily";
        LocalDate baseDate = requestedDate != null ? requestedDate : LocalDate.now().plusDays(1);
        LocalDate targetDate = firstValidScheduleDate(baseDate, schedulePref);
        task.setScheduledDate(targetDate);
        task.setStatus("RESCHEDULED");
        return taskRepository.save(task);
    }

    @Transactional
    public List<DailyLearningTask> rescheduleUnfinishedOverdue(Long userId) {
        LocalDate today = LocalDate.now();
        List<DailyLearningTask> overdue = taskRepository
                .findByUserIdAndScheduledDateBeforeAndStatusNot(userId, today, "COMPLETED");
        if (overdue.isEmpty()) {
            return List.of();
        }
        LearningPlan activePlan = planRepository.findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);
        String schedulePref = activePlan != null ? activePlan.getPreferredSchedule() : "Daily";
        int dailyBudget = parseDailyMinutes(activePlan != null ? activePlan.getDailyAvailability() : "30 minutes");

        LocalDate cursor = firstValidScheduleDate(today, schedulePref);
        int minutesUsed = taskRepository.findByUserIdAndScheduledDateOrderBySequenceOrderAsc(userId, cursor).stream()
                .mapToInt(DailyLearningTask::getEstimatedDurationMinutes)
                .sum();

        for (DailyLearningTask task : overdue) {
            if (minutesUsed > 0 && minutesUsed + task.getEstimatedDurationMinutes() > dailyBudget) {
                cursor = nextValidScheduleDate(cursor, schedulePref);
                minutesUsed = 0;
            }
            task.setScheduledDate(cursor);
            task.setStatus("RESCHEDULED");
            minutesUsed += task.getEstimatedDurationMinutes();
        }
        return taskRepository.saveAll(overdue);
    }

    @Transactional
    public DailyLearningTask addAdaptiveRevisionTask(Long userId, LearningModule module, String topic, String reason) {
        LearningPlan activePlan = planRepository.findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);
        String schedulePref = activePlan != null ? activePlan.getPreferredSchedule() : "Daily";
        LocalDate targetDate = firstValidScheduleDate(LocalDate.now(), schedulePref);

        DailyLearningTask revisionTask = DailyLearningTask.builder()
                .userId(userId)
                .module(module)
                .lessonId("REV-M" + module.getId() + "-" + Math.abs(topic.hashCode() % 10000))
                .title("Targeted Revision: " + topic)
                .description(reason)
                .learningObjective("Strengthen understanding of " + topic + " based on recent knowledge assessment.")
                .taskType("REVISION")
                .difficultyLevel(module.getDifficultyLevel())
                .estimatedDurationMinutes(20)
                .prerequisites(module.getTitle())
                .learningResources(module.getMarkdownContent())
                .completionCriteria("Review key notes and ask AI Mentor to quiz you on " + topic + ".")
                .scheduledDate(targetDate)
                .status("PENDING")
                .sequenceOrder(1)
                .build();
        return taskRepository.save(revisionTask);
    }

    public Map<String, Object> getSummary(Long userId) {
        LocalDate today = LocalDate.now();
        List<DailyLearningTask> allTasks = taskRepository.findByUserIdOrderByScheduledDateAscSequenceOrderAsc(userId);
        List<DailyLearningTask> todayTasks = allTasks.stream()
                .filter(t -> today.equals(t.getScheduledDate()))
                .toList();
        List<DailyLearningTask> overdueTasks = allTasks.stream()
                .filter(t -> t.getScheduledDate().isBefore(today) && !"COMPLETED".equalsIgnoreCase(t.getStatus()))
                .toList();

        LearningPlan activePlan = planRepository.findTopByUserIdOrderByCreatedAtDesc(userId).orElse(null);
        String availabilityLabel = activePlan != null && activePlan.getDailyAvailability() != null
                ? activePlan.getDailyAvailability()
                : "30 minutes";
        int dailyGoalMinutes = parseDailyMinutes(availabilityLabel);

        long completedToday = todayTasks.stream().filter(t -> "COMPLETED".equalsIgnoreCase(t.getStatus())).count();
        long totalToday = todayTasks.size();
        int remainingMinutesToday = todayTasks.stream()
                .filter(t -> !"COMPLETED".equalsIgnoreCase(t.getStatus()))
                .mapToInt(DailyLearningTask::getEstimatedDurationMinutes)
                .sum();
        int dailyPct = totalToday > 0 ? (int) Math.round((completedToday * 100.0) / totalToday) : 0;

        LocalDate weekAgo = today.minusDays(6);
        List<DailyLearningTask> weeklyCompleted = allTasks.stream()
                .filter(t -> "COMPLETED".equalsIgnoreCase(t.getStatus())
                        && t.getCompletedAt() != null
                        && !t.getCompletedAt().toLocalDate().isBefore(weekAgo))
                .toList();
        int weeklyMinutes = weeklyCompleted.stream()
                .mapToInt(DailyLearningTask::getEstimatedDurationMinutes)
                .sum();

        int streak = calculateStreak(userId, allTasks, today);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("todayGoalLabel", availabilityLabel);
        summary.put("todayGoalMinutes", dailyGoalMinutes);
        summary.put("totalTodayTasks", totalToday);
        summary.put("completedTodayTasks", completedToday);
        summary.put("remainingTodayTasks", Math.max(0, totalToday - completedToday));
        summary.put("estimatedRemainingMinutesToday", remainingMinutesToday);
        summary.put("dailyCompletionPercentage", dailyPct);
        summary.put("currentStreak", streak);
        summary.put("weeklyCompletedTasks", weeklyCompleted.size());
        summary.put("weeklyMinutesStudied", weeklyMinutes);
        summary.put("overdueTaskCount", overdueTasks.size());
        summary.put("totalCompletedTasks", allTasks.stream().filter(t -> "COMPLETED".equalsIgnoreCase(t.getStatus())).count());
        summary.put("totalPendingTasks", allTasks.stream().filter(t -> !"COMPLETED".equalsIgnoreCase(t.getStatus())).count());
        return summary;
    }

    private int calculateStreak(Long userId, List<DailyLearningTask> tasks, LocalDate today) {
        Set<LocalDate> activeDates = tasks.stream()
                .filter(t -> "COMPLETED".equalsIgnoreCase(t.getStatus()) && t.getCompletedAt() != null)
                .map(t -> t.getCompletedAt().toLocalDate())
                .collect(Collectors.toSet());

        List<DailyLog> logs = dailyLogRepository.findByUserIdAndLogDateBetween(userId, today.minusDays(60), today);
        for (DailyLog log : logs) {
            if (log.getLogDate() != null) {
                activeDates.add(log.getLogDate());
            }
        }

        int streak = 0;
        LocalDate cursor = activeDates.contains(today) ? today : today.minusDays(1);
        while (activeDates.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private void syncModuleProgressAndDailyLog(Long userId, DailyLearningTask completedTask) {
        LearningModule module = completedTask.getModule();
        if (module != null) {
            List<DailyLearningTask> moduleTasks = taskRepository
                    .findByUserIdAndModuleIdOrderBySequenceOrderAsc(userId, module.getId());
            if (!moduleTasks.isEmpty()) {
                long done = moduleTasks.stream().filter(t -> "COMPLETED".equalsIgnoreCase(t.getStatus())).count();
                int pct = (int) Math.min(100, Math.round((done * 100.0) / moduleTasks.size()));
                LearningProgress progress = progressRepository.findByUserIdAndModuleId(userId, module.getId())
                        .orElseGet(() -> LearningProgress.builder()
                                .userId(userId)
                                .module(module)
                                .startedAt(LocalDateTime.now())
                                .build());
                progress.setProgressPercentage(pct);
                progress.setLastAccessedAt(LocalDateTime.now());
                if (pct >= 100) {
                    progress.setStatus("COMPLETED");
                    progress.setCompletedAt(LocalDateTime.now());
                } else {
                    progress.setStatus("IN_PROGRESS");
                }
                progressRepository.save(progress);
            }
        }

        LocalDate today = LocalDate.now();
        DailyLog log = dailyLogRepository.findByUserIdAndLogDate(userId, today)
                .orElseGet(() -> DailyLog.builder()
                        .userId(userId)
                        .logDate(today)
                        .hoursLearned(0.0)
                        .nodesCompleted(0)
                        .xpGained(0)
                        .notes("")
                        .build());
        double currentHours = log.getHoursLearned() != null ? log.getHoursLearned() : 0.0;
        int currentXp = log.getXpGained() != null ? log.getXpGained() : 0;
        int currentNodes = log.getNodesCompleted() != null ? log.getNodesCompleted() : 0;
        log.setHoursLearned(Math.round((currentHours + (completedTask.getEstimatedDurationMinutes() / 60.0)) * 100.0) / 100.0);
        log.setNodesCompleted(currentNodes + 1);
        log.setXpGained(currentXp + Math.max(15, completedTask.getEstimatedDurationMinutes() * 2));
        dailyLogRepository.save(log);
    }

    private List<LearningModule> selectOrderedModules(String currentLevel) {
        List<LearningModule> active = moduleRepository.findByActiveTrueOrderBySequenceOrderAsc().stream()
                .filter(m -> !"COMING_SOON".equalsIgnoreCase(m.getAccessType()))
                .sorted(Comparator.comparing(LearningModule::getPhaseNumber)
                        .thenComparing(LearningModule::getSequenceOrder))
                .collect(Collectors.toList());

        String norm = currentLevel != null ? currentLevel.toLowerCase() : "absolute beginner";
        if (norm.contains("absolute") || norm.contains("beginner")) {
            // Respect prerequisite order starting from Phase 1 FREE & beginner modules first
            return active.stream().limit(6).toList();
        }
        return active.stream().limit(8).toList();
    }

    private List<TaskBlueprint> buildBlueprintsForModule(LearningModule module, int dailyBudgetMinutes) {
        int unitTime = Math.min(Math.max(10, dailyBudgetMinutes / 2), 30);
        if (dailyBudgetMinutes == 15) {
            unitTime = 15;
        }
        List<TaskBlueprint> result = new ArrayList<>();
        List<String> subtopics = module.getSubtopics() != null && !module.getSubtopics().isBlank()
                ? Arrays.stream(module.getSubtopics().split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                : List.of(module.getTitle());

        int idx = 1;
        for (int i = 0; i < subtopics.size(); i++) {
            String topic = subtopics.get(i);
            String type = switch (i % 3) {
                case 0 -> "CONCEPT_STUDY";
                case 1 -> "READ_DOCS";
                default -> "PRACTICE_PROMPT";
            };
            result.add(new TaskBlueprint(
                    "M" + module.getId() + "-T" + idx++,
                    (i == 0 ? "Understand: " : "Explore: ") + topic,
                    "Study \"" + topic + "\" inside " + module.getTitle() + " and connect it to real-world AI use cases.",
                    module.getLearningObjectives() != null ? module.getLearningObjectives() : "Master " + topic,
                    type,
                    unitTime,
                    module.getReadingMaterial() != null ? module.getReadingMaterial() : module.getDescription(),
                    "Read the guided notes and summarize \"" + topic + "\" in your own words."
            ));
        }

        if (module.getPracticalExercises() != null && !module.getPracticalExercises().isBlank()) {
            result.add(new TaskBlueprint(
                    "M" + module.getId() + "-EX",
                    "Practical Exercise: " + module.getTitle(),
                    module.getPracticalExercises(),
                    "Apply concepts hands-on using guided exercises.",
                    "EXERCISE",
                    Math.min(Math.max(15, unitTime), dailyBudgetMinutes),
                    module.getMarkdownContent(),
                    "Complete the practical steps and verify expected output."
            ));
        }

        if (module.getMiniProject() != null && !module.getMiniProject().isBlank() && dailyBudgetMinutes >= 30) {
            result.add(new TaskBlueprint(
                    "M" + module.getId() + "-PROJ",
                    "Mini-Project Milestone: " + module.getTitle(),
                    module.getMiniProject(),
                    "Build a tangible artifact consolidating the module skills.",
                    "MINI_PROJECT",
                    Math.min(dailyBudgetMinutes, 45),
                    module.getHandsOnAssignments(),
                    "Finish the mini-project deliverable and test edge cases."
            ));
        }

        result.add(new TaskBlueprint(
                "M" + module.getId() + "-REV",
                "Revise Module: " + module.getTitle(),
                "Review key terminology, subtopics (" + String.join(", ", subtopics) + "), and notes before assessment.",
                "Consolidate retention through active recall.",
                "REVISION",
                Math.min(15, dailyBudgetMinutes),
                module.getMarkdownContent(),
                "Review summary checklist and clarify doubts with AI Mentor."
        ));

        result.add(new TaskBlueprint(
                "M" + module.getId() + "-QUIZ",
                "Module Knowledge Assessment: " + module.getTitle(),
                module.getAssessmentSummary() != null ? module.getAssessmentSummary() : "Validate mastery of " + module.getTitle(),
                "Demonstrate comprehension and unlock personalized recommendations.",
                "QUIZ",
                Math.min(15, dailyBudgetMinutes),
                "Assessments Tab -> " + module.getTitle(),
                "Submit the module assessment and review weak-topic feedback."
        ));

        return result;
    }

    private LocalDate firstValidScheduleDate(LocalDate candidate, String preferredSchedule) {
        LocalDate date = candidate;
        int guard = 0;
        while (!matchesSchedule(date, preferredSchedule) && guard++ < 7) {
            date = date.plusDays(1);
        }
        return date;
    }

    private LocalDate nextValidScheduleDate(LocalDate current, String preferredSchedule) {
        return firstValidScheduleDate(current.plusDays(1), preferredSchedule);
    }

    private boolean matchesSchedule(LocalDate date, String preferredSchedule) {
        if (preferredSchedule == null) return true;
        String norm = preferredSchedule.toLowerCase();
        DayOfWeek dow = date.getDayOfWeek();
        boolean weekend = dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY;
        if (norm.contains("weekday")) return !weekend;
        if (norm.contains("weekend")) return weekend;
        return true; // Daily or Flexible
    }

    private record TaskBlueprint(
            String lessonId,
            String title,
            String description,
            String objective,
            String taskType,
            int durationMinutes,
            String resources,
            String completionCriteria
    ) {}
}
