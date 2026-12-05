package com.zbank.bureau.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "external_credit_records", uniqueConstraints = {
        @UniqueConstraint(name = "uk_bureau_doc", columnNames = {"document_type", "document_number"})
})
public class ExternalCreditRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "document_type", nullable = false, length = 50)
    private String documentType;

    @Column(name = "document_number", nullable = false, length = 100)
    private String documentNumber;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "credit_score", nullable = false)
    private Integer creditScore;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ExternalCreditRecord() {}

    public ExternalCreditRecord(String documentType, String documentNumber, String email, Integer creditScore, Instant updatedAt) {
        this.documentType = documentType.trim().toUpperCase();
        this.documentNumber = documentNumber.trim().toUpperCase();
        this.email = email != null ? email.trim().toLowerCase() : null;
        this.creditScore = creditScore;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public String getDocumentType() { return documentType; }
    public String getDocumentNumber() { return documentNumber; }
    public String getEmail() { return email; }
    public Integer getCreditScore() { return creditScore; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void updateScore(Integer creditScore, String email) {
        this.creditScore = creditScore;
        if (email != null) {
            this.email = email.trim().toLowerCase();
        }
        this.updatedAt = Instant.now();
    }
}
