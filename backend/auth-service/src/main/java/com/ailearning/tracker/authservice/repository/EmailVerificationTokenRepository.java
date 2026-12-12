package com.ailearning.tracker.authservice.repository;

import com.ailearning.tracker.authservice.model.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    Optional<EmailVerificationToken> findTopByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(String email);

    @Modifying
    @Query("UPDATE EmailVerificationToken t SET t.used = true WHERE LOWER(t.email) = LOWER(:email) AND t.used = false")
    void invalidateActiveTokensByEmail(@Param("email") String email);
}
