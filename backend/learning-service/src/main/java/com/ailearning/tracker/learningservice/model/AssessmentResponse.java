package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "assessment_responses", indexes = {
        @Index(name = "idx_responses_attempt", columnList = "attempt_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssessmentResponse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempt_id", nullable = false)
    private AssessmentAttempt attempt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "question_id", nullable = false)
    private AssessmentQuestion question;

    @Column(name = "submitted_answer", columnDefinition = "TEXT")
    private String submittedAnswer;

    @Builder.Default
    @Column(name = "is_correct", nullable = false)
    private Boolean isCorrect = false;

    @Builder.Default
    @Column(name = "obtained_marks", nullable = false)
    private Double obtainedMarks = 0.0;

    @Column(columnDefinition = "TEXT")
    private String feedback;
}
