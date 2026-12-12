package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "daily_learning_tasks", indexes = {
        @Index(name = "idx_daily_tasks_user_date", columnList = "user_id, scheduled_date"),
        @Index(name = "idx_daily_tasks_user_status", columnList = "user_id, status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DailyLearningTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "module_id", nullable = false)
    private LearningModule module;

    @Column(name = "lesson_id", length = 120)
    private String lessonId;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "learning_objective", columnDefinition = "TEXT")
    private String learningObjective;

    @Column(name = "task_type", nullable = false, length = 40)
    private String taskType; // READ_DOCS, WATCH_LESSON, CONCEPT_STUDY, PRACTICE_PROMPT, WRITE_CODE, EXERCISE, MINI_PROJECT, QUIZ, REVISION

    @Builder.Default
    @Column(name = "difficulty_level", nullable = false, length = 30)
    private String difficultyLevel = "ABSOLUTE_BEGINNER";

    @Builder.Default
    @Column(name = "estimated_duration_minutes", nullable = false)
    private Integer estimatedDurationMinutes = 15;

    @Column(columnDefinition = "TEXT")
    private String prerequisites;

    @Column(name = "learning_resources", columnDefinition = "TEXT")
    private String learningResources;

    @Column(name = "completion_criteria", length = 255)
    private String completionCriteria;

    @Column(name = "scheduled_date", nullable = false)
    private LocalDate scheduledDate;

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String status = "PENDING"; // PENDING, IN_PROGRESS, PAUSED, COMPLETED, RESCHEDULED

    @Builder.Default
    @Column(name = "sequence_order", nullable = false)
    private Integer sequenceOrder = 1;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
