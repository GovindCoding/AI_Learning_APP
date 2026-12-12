package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "assessment_attempts", indexes = {
        @Index(name = "idx_attempts_user", columnList = "user_id"),
        @Index(name = "idx_attempts_assessment", columnList = "assessment_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssessmentAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Double score;

    @Column(name = "total_questions", nullable = false)
    private Integer totalQuestions;

    @Column(name = "correct_answers", nullable = false)
    private Integer correctAnswers;

    @Builder.Default
    @Column(name = "time_taken_seconds", nullable = false)
    private Integer timeTakenSeconds = 0;

    @Column(nullable = false, length = 30)
    private String status; // PASSED, NEEDS_REVISION

    @Column(nullable = false, length = 30)
    private String band; // STRONG, GOOD, PARTIAL, REVISIT

    @Column(name = "topic_breakdown_json", columnDefinition = "TEXT")
    private String topicBreakdownJson;

    @Column(name = "recommendation_summary", columnDefinition = "TEXT")
    private String recommendationSummary;

    @Builder.Default
    @Column(name = "attempted_at", nullable = false, updatable = false)
    private LocalDateTime attemptedAt = LocalDateTime.now();
}
