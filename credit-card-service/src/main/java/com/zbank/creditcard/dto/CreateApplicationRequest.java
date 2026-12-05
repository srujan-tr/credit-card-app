package com.zbank.creditcard.dto;

import com.zbank.creditcard.domain.DocumentType;
import com.zbank.creditcard.domain.EmploymentType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateApplicationRequest(
        @NotNull(message = "customer is required")
        @Valid
        CustomerInput customer,

        @NotNull(message = "employment is required")
        @Valid
        EmploymentInput employment,

        @NotNull(message = "identityDocument is required")
        @Valid
        IdentityDocumentInput identityDocument,

        @Min(value = 0, message = "existingCreditCardCount must be >= 0")
        @Max(value = 50, message = "existingCreditCardCount must be <= 50")
        int existingCreditCardCount
) {
    public record CustomerInput(
            @NotBlank(message = "firstName is required")
            @Size(min = 2, max = 100)
            @Pattern(regexp = "^[A-Za-z][A-Za-z\\s'-]*$", message = "firstName contains invalid characters")
            String firstName,

            @NotBlank(message = "lastName is required")
            @Size(min = 2, max = 100)
            @Pattern(regexp = "^[A-Za-z][A-Za-z\\s'-]*$", message = "lastName contains invalid characters")
            String lastName,

            @NotBlank(message = "email is required")
            @Email(message = "email must be a valid email address")
            @Size(max = 150)
            String email,

            @NotBlank(message = "phoneNumber is required")
            @Pattern(regexp = "^[0-9]{10,15}$", message = "phoneNumber must be 10 to 15 digits")
            String phoneNumber,

            @NotNull(message = "dateOfBirth is required")
            @Past(message = "dateOfBirth must be in the past")
            LocalDate dateOfBirth
    ) {}

    public record EmploymentInput(
            @NotBlank(message = "employerName is required")
            @Size(min = 2, max = 150)
            String employerName,

            @NotNull(message = "employmentType is required")
            EmploymentType employmentType,

            @NotNull(message = "annualSalary is required")
            @DecimalMin(value = "0.01", message = "annualSalary must be greater than 0")
            BigDecimal annualSalary,

            @Pattern(regexp = "^[A-Z]{3}$", message = "currency must be a 3-letter ISO code")
            String currency
    ) {}

    public record IdentityDocumentInput(
            @NotNull(message = "documentType is required")
            DocumentType documentType,

            @NotBlank(message = "documentNumber is required")
            @Size(min = 4, max = 50)
            @Pattern(regexp = "^[A-Za-z0-9-]+$", message = "documentNumber must be alphanumeric")
            String documentNumber
    ) {}
}
