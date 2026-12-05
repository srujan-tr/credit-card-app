package com.zbank.creditcard.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 100)
    private String lastName;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(nullable = false, unique = true, length = 15)
    private String phoneNumber;

    @Column(nullable = false)
    private LocalDate dateOfBirth;

    @Column(nullable = false, length = 150)
    private String employerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private EmploymentType employmentType;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal annualSalary;

    @Column(nullable = false, length = 10)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private DocumentType documentType;

    @Column(nullable = false, length = 100)
    private String documentNumber;

    @Column(nullable = false)
    private Instant createdAt;

    protected Customer() {}

    public Customer(String firstName, String lastName, String email, String phoneNumber, LocalDate dateOfBirth,
                    String employerName, EmploymentType employmentType, BigDecimal annualSalary, String currency,
                    DocumentType documentType, String documentNumber) {
        this.firstName = firstName.trim();
        this.lastName = lastName.trim();
        this.email = email.trim().toLowerCase();
        this.phoneNumber = phoneNumber.trim();
        this.dateOfBirth = dateOfBirth;
        this.employerName = employerName.trim();
        this.employmentType = employmentType;
        this.annualSalary = annualSalary;
        this.currency = (currency == null || currency.isBlank()) ? "USD" : currency.trim().toUpperCase();
        this.documentType = documentType;
        this.documentNumber = documentNumber.trim().toUpperCase();
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public String getEmail() { return email; }
    public String getPhoneNumber() { return phoneNumber; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public String getEmployerName() { return employerName; }
    public EmploymentType getEmploymentType() { return employmentType; }
    public BigDecimal getAnnualSalary() { return annualSalary; }
    public String getCurrency() { return currency; }
    public DocumentType getDocumentType() { return documentType; }
    public String getDocumentNumber() { return documentNumber; }
    public Instant getCreatedAt() { return createdAt; }

    public String getDocumentNumberMasked() {
        if (documentNumber.length() <= 4) return "****";
        return "*".repeat(documentNumber.length() - 4) + documentNumber.substring(documentNumber.length() - 4);
    }
}
