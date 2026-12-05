package com.zbank.bureau.controller;

import com.zbank.bureau.domain.ExternalCreditRecord;
import com.zbank.bureau.dto.CreditBureauUpsertRequest;
import com.zbank.bureau.repository.ExternalCreditRecordRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/bureau/credit-scores")
@Validated
public class CreditBureauController {

    private final ExternalCreditRecordRepository repository;

    public CreditBureauController(ExternalCreditRecordRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/lookup")
    public ResponseEntity<ExternalCreditRecord> lookup(
            @RequestParam @NotBlank String documentType,
            @RequestParam @NotBlank String documentNumber) {
        return repository.findByDocumentTypeIgnoreCaseAndDocumentNumberIgnoreCase(
                        documentType.trim(), documentNumber.trim())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ExternalCreditRecord upsert(@Valid @RequestBody CreditBureauUpsertRequest request) {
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
        return repository.save(record);
    }
}
