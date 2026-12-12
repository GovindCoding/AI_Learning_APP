package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "mentor_feedback", indexes = {
        @Index(name = "idx_mentor_feedback_msg", columnList = "message_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MentorFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private MentorMessage message;

    @Column(nullable = false)
    private Boolean helpful;

    @Builder.Default
    @Column(name = "feedback_category", nullable = false, length = 40)
    private String feedbackCategory = "HELPFUL"; // HELPFUL, NOT_HELPFUL, INCORRECT_INFO, TOO_TECHNICAL, TOO_BASIC, NEEDS_EXAMPLES

    @Builder.Default
    @Column(name = "reviewed_by_admin", nullable = false)
    private Boolean reviewedByAdmin = false;

    @Column(length = 255)
    private String comment;

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
