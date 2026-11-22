package com.bosskin.repository.trial;

import com.bosskin.entity.trial.TrialSignup;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface TrialSignupRepository extends JpaRepository<TrialSignup, Long> {

    Optional<TrialSignup> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TrialSignup t WHERE t.tokenHash = :hash")
    Optional<TrialSignup> findByTokenHashForUpdate(@Param("hash") String hash);

    boolean existsByEmailIgnoreCaseAndStatusAndExpiresAtAfter(String email, TrialSignup.Status status, LocalDateTime now);

    long countByCreatedAtAfter(LocalDateTime after);
}
