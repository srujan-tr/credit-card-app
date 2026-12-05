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

    @Column(nullable = false, unique = true, length = 16)
    private String cardNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CardType cardType;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal creditLimit;

    @Column(nullable = false, length = 10)
    private String pin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CardStatus status;

    private Instant activatedAt;

    @Column(nullable = false)
    private Instant createdAt;

    protected CreditCard() {}

    public CreditCard(CreditCardApplication application, Customer customer, String cardNumber,
                      CardType cardType, BigDecimal creditLimit, String pin) {
        this.application = application;
        this.customer = customer;
        this.cardNumber = cardNumber;
        this.cardType = cardType;
        this.creditLimit = creditLimit;
        this.pin = pin;
        this.status = CardStatus.PENDING_ACTIVATION;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public CreditCardApplication getApplication() { return application; }
    public Customer getCustomer() { return customer; }
    public String getCardNumber() { return cardNumber; }
    public CardType getCardType() { return cardType; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public String getPin() { return pin; }
    public CardStatus getStatus() { return status; }
    public Instant getActivatedAt() { return activatedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public String getMaskedCardNumber() {
        return "XXXX-XXXX-XXXX-" + cardNumber.substring(cardNumber.length() - 4);
    }

    public void activateWithNewPin(String newPin) {
        this.pin = newPin;
        this.status = CardStatus.ACTIVE;
        this.activatedAt = Instant.now();
    }
}
