package com.zbank.creditcheck.repository;

import com.zbank.creditcheck.domain.CreditCheckRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CreditCheckRecordRepository extends JpaRepository<CreditCheckRecord, UUID> {
    Optional<CreditCheckRecord> findByApplicationId(UUID applicationId);
}
