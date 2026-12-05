package com.zbank.creditcard.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "employments")
public class Employment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, unique = true)
    private Customer customer;

    @Column(name = "employer_name", nullable = false, length = 150)
    private String employerName;

    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 30)
    private EmploymentType employmentType;

    @Column(name = "annual_salary", nullable = false, precision = 15, scale = 2)
    private BigDecimal annualSalary;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Employment() {}

    public Employment(Customer customer, String employerName, EmploymentType employmentType,
                      BigDecimal annualSalary, String currency) {
        this.customer = customer;
        this.employerName = employerName.trim();
        this.employmentType = employmentType;
        this.annualSalary = annualSalary;
        this.currency = (currency == null || currency.isBlank()) ? "USD" : currency.trim().toUpperCase();
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public Customer getCustomer() { return customer; }
    public String getEmployerName() { return employerName; }
    public EmploymentType getEmploymentType() { return employmentType; }
    public BigDecimal getAnnualSalary() { return annualSalary; }
    public String getCurrency() { return currency; }
    public Instant getCreatedAt() { return createdAt; }
}
