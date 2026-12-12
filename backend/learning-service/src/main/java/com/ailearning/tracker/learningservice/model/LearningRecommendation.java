package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "learning_recommendations", indexes = {
        @Index(name = "idx_recommendations_user", columnList = "user_id, status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearningRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "module_id")
    private LearningModule module;

    @Column(nullable = false, length = 120)
    private String topic;

    @Column(name = "recommendation_type", nullable = false, length = 40)
    private String recommendationType; // NEXT_MODULE, BRIEF_REVISION, EXTRA_PRACTICE, REVISIT_LESSONS

    @Column(columnDefinition = "TEXT", nullable = false)
    private String reason;

    @Column(name = "suggested_action", length = 255)
    private String suggestedAction;

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String status = "ACTIVE"; // ACTIVE, COMPLETED, DISMISSED

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
