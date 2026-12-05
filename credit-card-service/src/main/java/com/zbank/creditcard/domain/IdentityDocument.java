package com.zbank.creditcard.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "identity_documents")
public class IdentityDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 50)
    private DocumentType documentType;

    @Column(name = "document_number_encrypt", nullable = false, length = 255)
    private String documentNumberEncrypt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IdentityDocument() {}

    public IdentityDocument(Customer customer, DocumentType documentType, String documentNumberEncrypt) {
        this.customer = customer;
        this.documentType = documentType;
        this.documentNumberEncrypt = documentNumberEncrypt;
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Customer getCustomer() { return customer; }
    public DocumentType getDocumentType() { return documentType; }
    public String getDocumentNumberEncrypt() { return documentNumberEncrypt; }
    public Instant getCreatedAt() { return createdAt; }
}
