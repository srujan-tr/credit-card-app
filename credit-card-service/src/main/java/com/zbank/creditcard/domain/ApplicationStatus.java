package com.zbank.creditcard.domain;

public enum ApplicationStatus {
    SUBMITTED,
    CREDIT_CHECK_IN_PROGRESS,
    APPROVED,
    CARD_ISSUED,
    ADDITIONAL_DOCUMENTS_REQUIRED,
    REJECTED
}
