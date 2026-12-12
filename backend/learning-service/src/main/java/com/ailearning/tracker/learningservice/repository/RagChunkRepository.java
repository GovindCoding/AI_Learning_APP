package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.RagChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RagChunkRepository extends JpaRepository<RagChunk, Long> {
    List<RagChunk> findByDocumentApprovedTrue();
    List<RagChunk> findByDocumentIdOrderByChunkIndexAsc(Long documentId);
    void deleteByDocumentId(Long documentId);
}
