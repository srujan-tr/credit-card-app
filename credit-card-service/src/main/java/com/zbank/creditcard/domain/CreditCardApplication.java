package com.zbank.creditcard.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_card_applications")
public class CreditCardApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "application_number", nullable = false, unique = true, length = 50)
    private String applicationNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "existing_credit_card_count", nullable = false)
    private int existingCreditCardCount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 40)
    private ApplicationStatus status;

    @Column(name = "rejection_reason", length = 255)
    private String rejectionReason;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    protected CreditCardApplication() {}

    public CreditCardApplication(String applicationNumber, Customer customer, int existingCreditCardCount) {
        this.applicationNumber = applicationNumber;
        this.customer = customer;
        this.existingCreditCardCount = existingCreditCardCount;
        this.status = ApplicationStatus.CREDIT_CHECK_IN_PROGRESS;
        this.submittedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getApplicationNumber() { return applicationNumber; }
    public Customer getCustomer() { return customer; }
    public int getExistingCreditCardCount() { return existingCreditCardCount; }
    public ApplicationStatus getStatus() { return status; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getProcessedAt() { return processedAt; }

    public void markApproved() {
        this.status = ApplicationStatus.APPROVED;
        this.rejectionReason = null;
        this.processedAt = Instant.now();
    }

    public void markCardIssued() {
        this.status = ApplicationStatus.CARD_ISSUED;
        this.processedAt = Instant.now();
    }

    public void markAdditionalDocumentsRequired(String reason) {
        this.status = ApplicationStatus.ADDITIONAL_DOCUMENTS_REQUIRED;
        this.rejectionReason = reason;
        this.processedAt = Instant.now();
    }
}
