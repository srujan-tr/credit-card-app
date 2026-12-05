package com.zbank.creditcard.dto;

import com.zbank.creditcard.domain.ApplicationStatus;
import com.zbank.creditcard.domain.CardStatus;
import com.zbank.creditcard.domain.CardType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.util.UUID;

public final class CardDtos {

    private CardDtos() {}

    public record ApplyCardRequest(
            @NotNull(message = "applicationId is required")
            UUID applicationId
    ) {}

    public record IssuedCardInfo(
            UUID cardId,
            String cardNumber,
            CardType cardType,
            BigDecimal creditLimit,
            CardStatus status
    ) {}

    public record ApplyCardResponse(
            UUID applicationId,
            ApplicationStatus applicationStatus,
            IssuedCardInfo card,
            String message
    ) {}

    public record FirstTimeLoginRequest(
            @NotBlank(message = "cardNumber is required")
            @Pattern(regexp = "^[0-9]{16}$", message = "cardNumber must be 16 digits")
            String cardNumber,

            @NotBlank(message = "firstTimePin is required")
            @Pattern(regexp = "^[0-9]{4}$", message = "firstTimePin must be 4 digits")
            String firstTimePin,

            @NotBlank(message = "documentId is required")
            String documentId,

            @NotBlank(message = "newPin is required")
            @Pattern(regexp = "^[0-9]{4}$", message = "newPin must be 4 digits")
            String newPin,

            @NotBlank(message = "confirmNewPin is required")
            @Pattern(regexp = "^[0-9]{4}$", message = "confirmNewPin must be 4 digits")
            String confirmNewPin
    ) {}

    public record FirstTimeLoginResponse(
            UUID cardId,
            String cardNumberMasked,
            CardStatus status,
            String auditEvent,
            String message
    ) {}
}
