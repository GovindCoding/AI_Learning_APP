package com.ailearning.tracker.learningservice.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "mentor_messages", indexes = {
        @Index(name = "idx_mentor_msg_conv", columnList = "conversation_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MentorMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conversation_id", nullable = false)
    private MentorConversation conversation;

    @Column(nullable = false, length = 20)
    private String role; // user | assistant

    @Column(columnDefinition = "TEXT", nullable = false)
    private String message;

    @Column(name = "provider_used", length = 40)
    private String providerUsed;

    @Column(name = "model_used", length = 80)
    private String modelUsed;

    @Builder.Default
    @Column(name = "prompt_tokens")
    private Integer promptTokens = 0;

    @Builder.Default
    @Column(name = "completion_tokens")
    private Integer completionTokens = 0;

    @Builder.Default
    @Column(name = "total_tokens")
    private Integer totalTokens = 0;

    @Builder.Default
    @Column(name = "estimated_cost_usd")
    private Double estimatedCostUsd = 0.0;

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
