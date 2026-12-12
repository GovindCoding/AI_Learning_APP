package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.RagDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RagDocumentRepository extends JpaRepository<RagDocument, Long> {
    List<RagDocument> findAllByOrderByUpdatedAtDesc();
    List<RagDocument> findByApprovedTrueOrderByUpdatedAtDesc();
    List<RagDocument> findByCollectionNameAndApprovedTrue(String collectionName);
    boolean existsByModuleId(Long moduleId);
}
