package com.zbank.creditcard.repository;

import com.zbank.creditcard.domain.Employment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface EmploymentRepository extends JpaRepository<Employment, UUID> {
    Optional<Employment> findByCustomerId(UUID customerId);
}
