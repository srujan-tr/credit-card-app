package com.zbank.creditcard.dto;

import com.zbank.creditcard.domain.ApplicationStatus;
import com.zbank.creditcard.domain.CardStatus;
import com.zbank.creditcard.domain.CardType;
import com.zbank.creditcard.domain.DocumentType;
import com.zbank.creditcard.domain.EmploymentType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ApplicationDtos {

    private ApplicationDtos() {}

    public record ApplicationSubmitResponse(
            UUID applicationId,
            String applicationNumber,
            UUID customerId,
            ApplicationStatus applicationStatus,
            Integer creditScore,
            String message
    ) {}

    public record ApplicationStatusResponse(
            UUID applicationId,
            String applicationNumber,
            ApplicationStatus applicationStatus,
            Integer creditScore,
            String rejectionReason
    ) {}

    public record ApplicationDetailsResponse(
            UUID applicationId,
            String applicationNumber,
            ApplicationStatus applicationStatus,
            String rejectionReason,
            Instant submittedAt,
            Instant processedAt,
            CustomerSummary customer,
            EmploymentSummary employment,
            Integer creditScore,
            CardSummary card
    ) {}

    public record CustomerSummary(
            UUID customerId,
            String firstName,
            String lastName,
            String email,
            String phoneNumber
    ) {}

    public record EmploymentSummary(
            String employerName,
            EmploymentType employmentType,
            BigDecimal annualSalary,
            String currency
    ) {}

    public record CardSummary(
            UUID cardId,
            String cardNumber,
            CardType cardType,
            BigDecimal creditLimit,
            CardStatus status,
            Instant issuedAt,
            Instant activatedAt
    ) {}

    public record CustomerCardsResponse(
            UUID customerId,
            List<CardSummary> cards,
            int totalCards
    ) {}

    public record IdentityDocumentMasked(
            DocumentType documentType,
            String documentNumberMasked
    ) {}

    public record CustomerDetailsResponse(
            UUID customerId,
            String firstName,
            String lastName,
            String email,
            String phoneNumber,
            LocalDate dateOfBirth,
            EmploymentSummary employment,
            IdentityDocumentMasked identityDocument,
            Instant createdAt
    ) {}
}
