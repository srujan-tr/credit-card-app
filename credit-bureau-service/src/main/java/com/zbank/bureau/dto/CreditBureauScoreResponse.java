package com.zbank.bureau.dto;

import com.zbank.bureau.domain.ExternalCreditRecord;
import java.time.Instant;
import java.util.UUID;

public record CreditBureauScoreResponse(
        UUID id,
        String documentType,
        String documentNumber,
        String email,
        Integer creditScore,
        Instant updatedAt
) {
    public static CreditBureauScoreResponse from(ExternalCreditRecord record) {
        return new CreditBureauScoreResponse(
                record.getId(),
                record.getDocumentType(),
                record.getDocumentNumber(),
                record.getEmail(),
                record.getCreditScore(),
                record.getUpdatedAt()
        );
    }
}
