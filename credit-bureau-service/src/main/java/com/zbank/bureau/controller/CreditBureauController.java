package com.zbank.bureau.controller;

import com.zbank.bureau.dto.CreditBureauScoreResponse;
import com.zbank.bureau.dto.CreditBureauUpsertRequest;
import com.zbank.bureau.service.CreditBureauService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/bureau/credit-scores")
@Validated
public class CreditBureauController {

    private final CreditBureauService service;

    public CreditBureauController(CreditBureauService service) {
        this.service = service;
    }

    @GetMapping("/lookup")
    public ResponseEntity<CreditBureauScoreResponse> lookup(
            @RequestParam @NotBlank(message = "documentType is required") String documentType,
            @RequestParam @NotBlank(message = "documentNumber is required") String documentNumber) {
        return service.findCreditScore(documentType, documentNumber)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreditBureauScoreResponse upsert(@Valid @RequestBody CreditBureauUpsertRequest request) {
        return service.upsertCreditScore(request);
    }
}
