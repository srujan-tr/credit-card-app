package com.zbank.creditcard.repository;

import com.zbank.creditcard.domain.CreditCard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CreditCardRepository extends JpaRepository<CreditCard, UUID> {
    Optional<CreditCard> findByApplicationId(UUID applicationId);
    Optional<CreditCard> findByCardNumberHash(String cardNumberHash);
    List<CreditCard> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
