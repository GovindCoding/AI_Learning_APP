package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "interview_sessions", indexes = {
        @Index(name = "idx_interview_user", columnList = "user_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 60)
    private String track; // JAVA, SPRING_BOOT, MICROSERVICES, AI_ML, GEN_AI, LLM_RAG, AI_AGENTS

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String difficulty = "BEGINNER";

    @Builder.Default
    @Column(name = "current_question_index", nullable = false)
    private Integer currentQuestionIndex = 0;

    @Column(name = "questions_json", columnDefinition = "TEXT", nullable = false)
    private String questionsJson;

    @Builder.Default
    @Column(name = "answers_json", columnDefinition = "TEXT")
    private String answersJson = "[]";

    @Builder.Default
    @Column(name = "readiness_score")
    private Double readinessScore = 0.0;

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String status = "IN_PROGRESS"; // IN_PROGRESS, COMPLETED

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
