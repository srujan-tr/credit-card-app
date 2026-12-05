package com.zbank.creditcheck.controller;

import com.zbank.creditcheck.domain.CreditCheckRecord;
import com.zbank.creditcheck.service.CreditCheckProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/credit-checks")
public class CreditCheckController {

    private final CreditCheckProcessor processor;

    public CreditCheckController(CreditCheckProcessor processor) {
        this.processor = processor;
    }

    @GetMapping("/{applicationId}")
    public ResponseEntity<CreditCheckRecord> getByApplicationId(@PathVariable UUID applicationId) {
        return processor.findByApplicationId(applicationId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
