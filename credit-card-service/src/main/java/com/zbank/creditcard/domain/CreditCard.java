package com.zbank.creditcard.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "credit_cards")
public class CreditCard {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "application_id", nullable = false, unique = true)
    private CreditCardApplication application;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Column(name = "card_number", nullable = false, length = 255)
    private String cardNumberEncrypted;

    @Column(name = "card_number_hash", nullable = false, unique = true, length = 64)
    private String cardNumberHash;

    @Column(name = "card_last4", nullable = false, length = 4)
    private String cardLast4;

    @Enumerated(EnumType.STRING)
    @Column(name = "card_type", nullable = false, length = 30)
    private CardType cardType;

    @Column(name = "credit_limit", nullable = false, precision = 15, scale = 2)
    private BigDecimal creditLimit;

    @Column(name = "pin", nullable = false, length = 255)
    private String pinHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private CardStatus status;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected CreditCard() {}

    public CreditCard(CreditCardApplication application, Customer customer, String cardNumberEncrypted,
                      String cardNumberHash, String cardLast4, CardType cardType, BigDecimal creditLimit,
                      String pinHash) {
        this.application = application;
        this.customer = customer;
        this.cardNumberEncrypted = cardNumberEncrypted;
        this.cardNumberHash = cardNumberHash;
        this.cardLast4 = cardLast4;
        this.cardType = cardType;
        this.creditLimit = creditLimit;
        this.pinHash = pinHash;
        this.status = CardStatus.PENDING_ACTIVATION;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public CreditCardApplication getApplication() { return application; }
    public Customer getCustomer() { return customer; }
    public String getCardNumberEncrypted() { return cardNumberEncrypted; }
    public String getCardNumberHash() { return cardNumberHash; }
    public String getCardLast4() { return cardLast4; }
    public CardType getCardType() { return cardType; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public String getPinHash() { return pinHash; }
    public CardStatus getStatus() { return status; }
    public Instant getActivatedAt() { return activatedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public String getMaskedCardNumber() {
        return "XXXX-XXXX-XXXX-" + cardLast4;
    }

    public void activateWithNewPin(String newPinHash) {
        this.pinHash = newPinHash;
        this.status = CardStatus.ACTIVE;
        this.activatedAt = Instant.now();
    }
}
