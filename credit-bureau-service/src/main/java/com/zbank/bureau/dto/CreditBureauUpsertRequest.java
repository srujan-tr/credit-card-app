package com.zbank.bureau.dto;

import jakarta.validation.constraints.*;

public record CreditBureauUpsertRequest(
        @NotBlank(message = "documentType is required")
        @Size(max = 50)
        String documentType,

        @NotBlank(message = "documentNumber is required")
        @Size(min = 4, max = 100)
        String documentNumber,

        @Email(message = "email must be valid")
        String email,

        @NotNull(message = "creditScore is required")
        @Min(value = 0, message = "creditScore must be >= 0")
        @Max(value = 900, message = "creditScore must be <= 900")
        Integer creditScore
) {}
