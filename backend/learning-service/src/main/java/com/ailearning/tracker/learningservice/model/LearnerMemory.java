package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "learner_memories", indexes = {
        @Index(name = "idx_learner_memories_user", columnList = "user_id, memory_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearnerMemory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "memory_type", nullable = false, length = 40)
    private String memoryType; // LEARNED_TOPIC, STRUGGLE_TOPIC, FAQ, PREFERENCE, MISCONCEPTION, GOAL

    @Column(nullable = false, length = 120)
    private String topic;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String content;

    @Builder.Default
    @Column(name = "confidence_level", nullable = false, length = 30)
    private String confidenceLevel = "MEDIUM"; // LOW, MEDIUM, HIGH

    @Builder.Default
    @Column(nullable = false, length = 40)
    private String source = "MENTOR"; // USER, MENTOR, ASSESSMENT

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
