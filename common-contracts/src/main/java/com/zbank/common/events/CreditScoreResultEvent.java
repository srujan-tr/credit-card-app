package com.zbank.common.events;

import java.time.Instant;
import java.util.UUID;

public record CreditScoreResultEvent(
        UUID applicationId,
        String applicationNumber,
        UUID customerId,
        String customerName,
        String customerEmail,
        int creditScore,
        String scoreSource,
        Instant calculatedAt
) {}
