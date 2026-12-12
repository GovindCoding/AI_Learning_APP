package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "guided_projects")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GuidedProject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String slug;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, length = 30)
    private String difficulty;

    @Column(name = "tech_stack", nullable = false, length = 255)
    private String techStack;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String objectives;

    @Column(columnDefinition = "TEXT")
    private String prerequisites;

    @Column(name = "architecture_summary", columnDefinition = "TEXT", nullable = false)
    private String architectureSummary;

    @Column(name = "milestones_json", columnDefinition = "TEXT", nullable = false)
    private String milestonesJson;

    @Column(name = "testing_instructions", columnDefinition = "TEXT")
    private String testingInstructions;

    @Column(name = "evaluation_criteria", columnDefinition = "TEXT")
    private String evaluationCriteria;

    @Builder.Default
    @Column(nullable = false)
    private Boolean active = true;
}
