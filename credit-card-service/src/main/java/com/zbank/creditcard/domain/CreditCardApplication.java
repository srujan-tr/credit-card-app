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

    @Column(nullable = false, unique = true, length = 50)
    private String applicationNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(nullable = false)
    private int existingCreditCardCount;

    private Integer creditScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ApplicationStatus status;

    @Column(length = 255)
    private String rejectionReason;

    @Column(nullable = false)
    private Instant submittedAt;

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
    public Integer getCreditScore() { return creditScore; }
    public ApplicationStatus getStatus() { return status; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getProcessedAt() { return processedAt; }

    public void applyScoreApproved(int score) {
        this.creditScore = score;
        this.status = ApplicationStatus.APPROVED;
        this.rejectionReason = null;
        this.processedAt = Instant.now();
    }

    public void applyScoreAdditionalDocs(int score, String reason) {
        this.creditScore = score;
        this.status = ApplicationStatus.ADDITIONAL_DOCUMENTS_REQUIRED;
        this.rejectionReason = reason;
        this.processedAt = Instant.now();
    }

    public void markCardIssued() {
        this.status = ApplicationStatus.CARD_ISSUED;
        this.processedAt = Instant.now();
    }
}
