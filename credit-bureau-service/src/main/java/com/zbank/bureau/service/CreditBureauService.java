package com.zbank.bureau.service;

import com.zbank.bureau.domain.ExternalCreditRecord;
import com.zbank.bureau.dto.CreditBureauScoreResponse;
import com.zbank.bureau.dto.CreditBureauUpsertRequest;
import com.zbank.bureau.repository.ExternalCreditRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

@Service
public class CreditBureauService {

    private final ExternalCreditRecordRepository repository;

    public CreditBureauService(ExternalCreditRecordRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Optional<CreditBureauScoreResponse> findCreditScore(String documentType, String documentNumber) {
        return repository.findByDocumentTypeIgnoreCaseAndDocumentNumberIgnoreCase(
                        documentType.trim(), documentNumber.trim())
                .map(CreditBureauScoreResponse::from);
    }

    @Transactional
    public CreditBureauScoreResponse upsertCreditScore(CreditBureauUpsertRequest request) {
        ExternalCreditRecord record = repository
                .findByDocumentTypeIgnoreCaseAndDocumentNumberIgnoreCase(
                        request.documentType().trim(), request.documentNumber().trim())
                .map(existing -> {
                    existing.updateScore(request.creditScore(), request.email());
                    return existing;
                })
                .orElseGet(() -> new ExternalCreditRecord(
                        request.documentType(),
                        request.documentNumber(),
                        request.email(),
                        request.creditScore(),
                        Instant.now()
                ));

        return CreditBureauScoreResponse.from(repository.save(record));
    }
}
