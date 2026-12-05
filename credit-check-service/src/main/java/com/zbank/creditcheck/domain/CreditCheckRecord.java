package com.zbank.creditcheck.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_check_records")
public class CreditCheckRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "application_id", nullable = false, unique = true)
    private UUID applicationId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "annual_salary", nullable = false, precision = 15, scale = 2)
    private BigDecimal annualSalary;

    @Column(name = "existing_credit_card_count", nullable = false)
    private int existingCreditCardCount;

    @Column(name = "credit_score", nullable = false)
    private int creditScore;

    @Column(name = "score_source", nullable = false, length = 30)
    private String scoreSource;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt;

    protected CreditCheckRecord() {}

    public CreditCheckRecord(UUID applicationId, UUID customerId, BigDecimal annualSalary,
                             int existingCreditCardCount, int creditScore, String scoreSource,
                             Instant calculatedAt) {
        this.applicationId = applicationId;
        this.customerId = customerId;
        this.annualSalary = annualSalary;
        this.existingCreditCardCount = existingCreditCardCount;
        this.creditScore = creditScore;
        this.scoreSource = scoreSource;
        this.calculatedAt = calculatedAt;
    }

    public UUID getId() { return id; }
    public UUID getApplicationId() { return applicationId; }
    public UUID getCustomerId() { return customerId; }
    public BigDecimal getAnnualSalary() { return annualSalary; }
    public int getExistingCreditCardCount() { return existingCreditCardCount; }
    public int getCreditScore() { return creditScore; }
    public String getScoreSource() { return scoreSource; }
    public Instant getCalculatedAt() { return calculatedAt; }
}
