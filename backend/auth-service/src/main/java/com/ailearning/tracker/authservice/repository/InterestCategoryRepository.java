package com.ailearning.tracker.authservice.repository;

import com.ailearning.tracker.authservice.model.InterestCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface InterestCategoryRepository extends JpaRepository<InterestCategory, Long> {
    List<InterestCategory> findByActiveTrueOrderByCategoryTypeAscIdAsc();
    List<InterestCategory> findAllByOrderByCategoryTypeAscIdAsc();
    Optional<InterestCategory> findByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCase(String name);
}
