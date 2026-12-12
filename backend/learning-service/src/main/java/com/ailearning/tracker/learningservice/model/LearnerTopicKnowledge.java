package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "learner_topic_knowledge",
        uniqueConstraints = {@UniqueConstraint(name = "uk_user_topic_knowledge", columnNames = {"user_id", "topic_key"})},
        indexes = {@Index(name = "idx_learner_knowledge_state", columnList = "user_id, knowledge_state")})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearnerTopicKnowledge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "domain_name", nullable = false, length = 80)
    private String domainName;

    @Column(name = "topic_key", nullable = false, length = 80)
    private String topicKey;

    @Column(name = "topic_title", nullable = false, length = 150)
    private String topicTitle;

    @Builder.Default
    @Column(name = "knowledge_state", nullable = false, length = 30)
    private String knowledgeState = "NOT_STARTED"; // NOT_STARTED, INTRODUCED, LEARNING, PARTIALLY_UNDERSTOOD, UNDERSTOOD, MASTERED, NEEDS_REVISION

    @Builder.Default
    @Column(name = "confidence_score", nullable = false)
    private Double confidenceScore = 0.0;

    @Builder.Default
    @Column(name = "previous_confidence_score", nullable = false)
    private Double previousConfidenceScore = 0.0;

    @Builder.Default
    @Column(name = "prerequisites_json", columnDefinition = "TEXT")
    private String prerequisitesJson = "[]";

    @Builder.Default
    @Column(name = "evidence_summary_json", columnDefinition = "TEXT")
    private String evidenceSummaryJson = "[]";

    @Builder.Default
    @Column(name = "assessment_history_json", columnDefinition = "TEXT")
    private String assessmentHistoryJson = "[]";

    @Column(name = "last_evaluated_at")
    private LocalDateTime lastEvaluatedAt;

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
