package com.ailearning.tracker.toolsnewsservice.repository;

import com.ailearning.tracker.toolsnewsservice.model.CyberIncident;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CyberIncidentRepository extends JpaRepository<CyberIncident, Long>, JpaSpecificationExecutor<CyberIncident> {
    Optional<CyberIncident> findFirstByDuplicateHash(String duplicateHash);
    List<CyberIncident> findAllByOrderByPublishedAtDesc();
}
