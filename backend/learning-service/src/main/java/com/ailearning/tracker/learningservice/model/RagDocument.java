package com.ailearning.tracker.learningservice.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "rag_documents", indexes = {
        @Index(name = "idx_rag_docs_collection", columnList = "collection_name, approved")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RagDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "source_type", nullable = false, length = 30)
    private String sourceType; // MODULE, MARKDOWN, PDF, DOCX, PPTX, CODE, DOC

    @Builder.Default
    @Column(name = "collection_name", nullable = false, length = 80)
    private String collectionName = "CORE_CURRICULUM";

    @Column(name = "module_id")
    private Long moduleId;

    @Column(name = "metadata_tags", length = 255)
    private String metadataTags;

    @Column(name = "content_hash", length = 64)
    private String contentHash;

    @Builder.Default
    @Column(nullable = false)
    private Boolean approved = true;

    @Column(name = "uploaded_by")
    private Long uploadedBy;

    @Builder.Default
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
