package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "project_progress", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_project", columnNames = {"user_id", "project_id"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProjectProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "project_id", nullable = false)
    private GuidedProject project;

    @Builder.Default
    @Column(name = "current_milestone_index", nullable = false)
    private Integer currentMilestoneIndex = 0;

    @Builder.Default
    @Column(name = "completed_milestones_json", columnDefinition = "TEXT")
    private String completedMilestonesJson = "[]";

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String status = "IN_PROGRESS";

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
