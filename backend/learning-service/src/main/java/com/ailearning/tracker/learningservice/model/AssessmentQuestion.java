package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "assessment_questions", indexes = {
        @Index(name = "idx_questions_assessment", columnList = "assessment_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssessmentQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assessment_id", nullable = false)
    private Assessment assessment;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String question;

    @Column(name = "question_type", nullable = false, length = 30)
    private String questionType; // MCQ_SINGLE, MCQ_MULTI, TRUE_FALSE, FILL_BLANK, SHORT_ANSWER, PRACTICAL, SCENARIO

    @Column(name = "options_json", columnDefinition = "TEXT")
    private String optionsJson;

    @Column(name = "correct_answer", columnDefinition = "TEXT", nullable = false)
    private String correctAnswer;

    @Column(columnDefinition = "TEXT")
    private String rubric;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Builder.Default
    @Column(name = "difficulty_level", nullable = false, length = 30)
    private String difficultyLevel = "BEGINNER";

    @Column(nullable = false, length = 120)
    private String topic;

    @Builder.Default
    @Column(nullable = false)
    private Integer marks = 1;

    @Builder.Default
    @Column(name = "ai_generated", nullable = false)
    private Boolean aiGenerated = false;

    @Builder.Default
    @Column(name = "review_status", nullable = false, length = 30)
    private String reviewStatus = "APPROVED"; // APPROVED, DRAFT_AI, REJECTED

    @Builder.Default
    @Column(nullable = false)
    private Boolean active = true;
}
