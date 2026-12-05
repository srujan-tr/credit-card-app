package com.zbank.creditcard.repository;

import com.zbank.creditcard.domain.IdentityDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface IdentityDocumentRepository extends JpaRepository<IdentityDocument, UUID> {
    List<IdentityDocument> findByCustomerId(UUID customerId);
}
