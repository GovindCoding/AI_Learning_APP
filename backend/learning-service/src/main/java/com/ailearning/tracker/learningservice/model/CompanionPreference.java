package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "companion_preferences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanionPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Builder.Default
    @Column(name = "interaction_mode", nullable = false, length = 30)
    private String interactionMode = "DIRECT"; // DIRECT, SOCRATIC, GUIDED, PRACTICE

    @Builder.Default
    @Column(name = "teaching_mode", nullable = false, length = 30)
    private String teachingMode = "BEGINNER"; // BEGINNER, DETAILED, PRACTICAL, INTERVIEW, EXPERT

    @Builder.Default
    @Column(name = "preferred_language", nullable = false, length = 10)
    private String preferredLanguage = "EN"; // EN, HI, MR

    @Builder.Default
    @Column(name = "default_coding_language", nullable = false, length = 20)
    private String defaultCodingLanguage = "Python";

    @Builder.Default
    @Column(name = "revision_reminders_enabled", nullable = false)
    private Boolean revisionRemindersEnabled = true;

    @Builder.Default
    @Column(name = "voice_auto_speak", nullable = false)
    private Boolean voiceAutoSpeak = false;

    @Builder.Default
    @Column(name = "playback_speed", nullable = false)
    private Double playbackSpeed = 1.0;

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
