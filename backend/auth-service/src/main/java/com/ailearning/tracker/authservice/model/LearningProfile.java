package com.ailearning.tracker.authservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "learning_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearningProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "current_level", nullable = false, length = 40)
    private String currentLevel;

    @Column(name = "learning_objectives", columnDefinition = "TEXT", nullable = false)
    private String learningObjectives;

    @Column(name = "programming_experience", length = 40)
    private String programmingExperience;

    @Column(name = "programming_languages", length = 255)
    private String programmingLanguages;

    @Column(name = "development_experience", length = 60)
    private String developmentExperience;

    @Column(name = "preferred_learning_style", length = 40)
    private String preferredLearningStyle;

    @Column(name = "daily_availability", nullable = false, length = 40)
    private String dailyAvailability;

    @Column(name = "preferred_schedule", nullable = false, length = 40)
    private String preferredSchedule;

    @Builder.Default
    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
