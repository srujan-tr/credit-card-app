package com.zbank.creditcard.repository;

import com.zbank.creditcard.domain.CreditScore;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CreditScoreRepository extends JpaRepository<CreditScore, UUID> {
    Optional<CreditScore> findByApplicationId(UUID applicationId);
}
