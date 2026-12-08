package com.ailearning.tracker.toolsnewsservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "cyber_incidents")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CyberIncident {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String headline;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String summary;

    @Column(name = "published_at", nullable = false)
    private LocalDateTime publishedAt;

    @Column(nullable = false, length = 100)
    private String source;

    @Column(name = "source_url", columnDefinition = "TEXT", nullable = false)
    private String sourceUrl;

    @Column(name = "threat_category", nullable = false, length = 100)
    private String threatCategory;

    @Column(name = "affected_organization")
    private String affectedOrganization;

    @Column(name = "affected_industry")
    private String affectedIndustry;

    @Column(name = "affected_technology")
    private String affectedTechnology;

    @Column(nullable = false, length = 30)
    private String severity; // Critical, High, Medium, Low, Informational

    @Column(name = "ai_related", nullable = false)
    @Builder.Default
    private Boolean aiRelated = false;

    @Column(name = "ai_attack_type")
    private String aiAttackType;

    @Column(name = "threat_status", nullable = false, length = 40)
    @Builder.Default
    private String threatStatus = "CONFIRMED_INCIDENT"; // CONFIRMED_INCIDENT, CONFIRMED_ADVISORY, EMERGING_THREAT, THEORETICAL_RISK

    @Column(name = "cve_ids")
    private String cveIds;

    @Column(name = "cvss_score")
    private Double cvssScore;

    @Column(name = "attack_type")
    private String attackType;

    @Column(name = "attack_vector")
    private String attackVector;

    @Column(name = "affected_systems", columnDefinition = "TEXT")
    private String affectedSystems;

    @Column(columnDefinition = "TEXT")
    private String iocs;

    @Column(name = "mitre_techniques", columnDefinition = "TEXT")
    private String mitreTechniques;

    @Column(name = "defensive_actions", columnDefinition = "TEXT")
    private String defensiveActions;

    @Column(name = "attribution_status")
    private String attributionStatus;

    @Column(columnDefinition = "TEXT")
    private String tags;

    @Column(name = "duplicate_hash", unique = true)
    private String duplicateHash;

    @Column(name = "created_at")
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
}
