package com.ailearning.tracker.authservice.repository;

import com.ailearning.tracker.authservice.model.UserInterest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserInterestRepository extends JpaRepository<UserInterest, Long> {
    List<UserInterest> findByUserId(Long userId);

    @Modifying
    void deleteByUserId(Long userId);
}
