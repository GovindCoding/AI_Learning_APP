package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "learning_modules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LearningModule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "phase_number", nullable = false)
    private Integer phaseNumber;

    @Column(name = "phase_name", nullable = false, length = 120)
    private String phaseName;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(nullable = false, length = 80)
    private String category;

    @Column(columnDefinition = "TEXT")
    private String subtopics;

    @Column(name = "difficulty_level", nullable = false, length = 30)
    private String difficultyLevel; // ABSOLUTE_BEGINNER, BEGINNER, INTERMEDIATE, ADVANCED

    @Column(name = "access_type", nullable = false, length = 20)
    private String accessType; // FREE, PAID, PREMIUM, COMING_SOON

    @Column(name = "estimated_duration", nullable = false, length = 50)
    private String estimatedDuration;

    @Column(name = "duration_hours", nullable = false)
    private Double durationHours;

    @Column(columnDefinition = "TEXT")
    private String prerequisites;

    @Column(name = "learning_objectives", columnDefinition = "TEXT")
    private String learningObjectives;

    @Column(name = "reading_material", columnDefinition = "TEXT")
    private String readingMaterial;

    @Column(name = "markdown_content", columnDefinition = "TEXT")
    private String markdownContent;

    @Column(name = "practical_exercises", columnDefinition = "TEXT")
    private String practicalExercises;

    @Column(name = "hands_on_assignments", columnDefinition = "TEXT")
    private String handsOnAssignments;

    @Column(name = "mini_project", columnDefinition = "TEXT")
    private String miniProject;

    @Column(name = "assessment_summary", columnDefinition = "TEXT")
    private String assessmentSummary;

    @Column(name = "sequence_order", nullable = false)
    private Integer sequenceOrder;

    @Builder.Default
    @Column(nullable = false)
    private Boolean active = true;
}
