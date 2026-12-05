package com.zbank.bureau.repository;

import com.zbank.bureau.domain.ExternalCreditRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ExternalCreditRecordRepository extends JpaRepository<ExternalCreditRecord, UUID> {
    Optional<ExternalCreditRecord> findByDocumentTypeIgnoreCaseAndDocumentNumberIgnoreCase(
            String documentType, String documentNumber);
}
