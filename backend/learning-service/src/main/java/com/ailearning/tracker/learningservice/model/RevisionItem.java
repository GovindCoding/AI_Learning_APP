package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "revision_items", indexes = {
        @Index(name = "idx_revision_user_date", columnList = "user_id, next_review_date, active")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevisionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "module_id")
    private Long moduleId;

    @Column(nullable = false, length = 120)
    private String topic;

    @Column(name = "question_front", columnDefinition = "TEXT", nullable = false)
    private String questionFront;

    @Column(name = "answer_back", columnDefinition = "TEXT", nullable = false)
    private String answerBack;

    @Builder.Default
    @Column(name = "ease_factor", nullable = false)
    private Double easeFactor = 2.5;

    @Builder.Default
    @Column(name = "interval_days", nullable = false)
    private Integer intervalDays = 1;

    @Builder.Default
    @Column(nullable = false)
    private Integer repetitions = 0;

    @Column(name = "next_review_date", nullable = false)
    private LocalDate nextReviewDate;

    @Builder.Default
    @Column(name = "last_quality_score")
    private Integer lastQualityScore = 0;

    @Builder.Default
    @Column(nullable = false)
    private Boolean active = true;
}
