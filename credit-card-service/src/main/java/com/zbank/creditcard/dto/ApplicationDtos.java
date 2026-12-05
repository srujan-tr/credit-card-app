package com.zbank.creditcard.dto;

import com.zbank.creditcard.domain.*;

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
            String message
    ) {}

    public record ApplicationDetailsResponse(
            UUID applicationId,
            String applicationNumber,
            ApplicationStatus applicationStatus,
            String rejectionReason,
            Instant submittedAt,
            CustomerSummary customer,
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

    public record CustomerDetailsResponse(
            UUID customerId,
            String firstName,
            String lastName,
            String email,
            String phoneNumber,
            LocalDate dateOfBirth,
            String employerName,
            EmploymentType employmentType,
            BigDecimal annualSalary,
            String currency,
            DocumentType documentType,
            String documentNumberMasked,
            Instant createdAt
    ) {}
}
