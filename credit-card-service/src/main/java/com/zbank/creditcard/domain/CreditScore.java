package com.zbank.creditcard.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_scores")
public class CreditScore {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false, unique = true)
    private CreditCardApplication application;

    @Column(name = "score", nullable = false)
    private Integer score;

    @Column(name = "calculated_at", nullable = false)
    private Instant calculatedAt;

    protected CreditScore() {}

    public CreditScore(Customer customer, CreditCardApplication application, Integer score, Instant calculatedAt) {
        this.customer = customer;
        this.application = application;
        this.score = score;
        this.calculatedAt = calculatedAt;
    }

    public UUID getId() { return id; }
    public Customer getCustomer() { return customer; }
    public CreditCardApplication getApplication() { return application; }
    public Integer getScore() { return score; }
    public Instant getCalculatedAt() { return calculatedAt; }
}
