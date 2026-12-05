package com.zbank.creditcard.repository;

import com.zbank.creditcard.domain.CreditCardApplication;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CreditCardApplicationRepository extends JpaRepository<CreditCardApplication, UUID> {
}
