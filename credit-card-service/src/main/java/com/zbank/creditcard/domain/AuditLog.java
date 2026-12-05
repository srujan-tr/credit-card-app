package com.zbank.creditcard.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "card_id")
    private UUID cardId;

    @Column(name = "event_type", nullable = false, length = 50)
    private String eventType;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AuditLog() {}

    public AuditLog(UUID customerId, UUID cardId, String eventType, String description) {
        this.customerId = customerId;
        this.cardId = cardId;
        this.eventType = eventType;
        this.description = description;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public UUID getCardId() { return cardId; }
    public String getEventType() { return eventType; }
    public String getDescription() { return description; }
    public Instant getCreatedAt() { return createdAt; }
}
