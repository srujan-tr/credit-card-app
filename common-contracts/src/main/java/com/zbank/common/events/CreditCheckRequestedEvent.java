package com.zbank.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreditCheckRequestedEvent(
        UUID applicationId,
        String applicationNumber,
        UUID customerId,
        String customerName,
        String customerEmail,
        String documentType,
        String documentNumber,
        BigDecimal annualSalary,
        int existingCreditCardCount,
        Instant requestedAt
) {}
