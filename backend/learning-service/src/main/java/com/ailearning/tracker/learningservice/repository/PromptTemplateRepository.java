package com.ailearning.tracker.learningservice.repository;

import com.ailearning.tracker.learningservice.model.PromptTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PromptTemplateRepository extends JpaRepository<PromptTemplate, Long> {
    Optional<PromptTemplate> findByTemplateKeyAndApprovedTrueAndActiveTrue(String templateKey);
    List<PromptTemplate> findAllByOrderByUpdatedAtDesc();
}
