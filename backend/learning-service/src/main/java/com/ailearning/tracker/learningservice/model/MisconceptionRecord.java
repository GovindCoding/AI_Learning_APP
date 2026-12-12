package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "misconception_records", indexes = {
        @Index(name = "idx_misconceptions_user", columnList = "user_id, resolved")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MisconceptionRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 120)
    private String topic;

    @Column(name = "misconception_pattern", nullable = false, length = 180)
    private String misconceptionPattern;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String clarification;

    @Column(name = "contrasting_example", columnDefinition = "TEXT")
    private String contrastingExample;

    @Column(name = "recommended_module_id")
    private Long recommendedModuleId;

    @Builder.Default
    @Column(name = "occurrence_count", nullable = false)
    private Integer occurrenceCount = 1;

    @Builder.Default
    @Column(nullable = false)
    private Boolean resolved = false;

    @Builder.Default
    @Column(name = "last_seen_at", nullable = false)
    private LocalDateTime lastSeenAt = LocalDateTime.now();
}
