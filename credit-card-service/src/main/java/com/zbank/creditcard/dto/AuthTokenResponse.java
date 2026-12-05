package com.zbank.creditcard.dto;

import java.time.Instant;

public record AuthTokenResponse(
        String accessToken,
        String tokenType,
        Instant expiresAt,
        String username,
        String role
) {}
