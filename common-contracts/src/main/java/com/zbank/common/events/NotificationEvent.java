package com.zbank.common.events;

import java.time.Instant;
import java.util.UUID;

public record NotificationEvent(
        UUID applicationId,
        UUID customerId,
        String recipientEmail,
        String eventType,
        String subject,
        String message,
        Instant createdAt
) {}
