package com.zbank.creditcard.repository;

import com.zbank.creditcard.domain.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    List<AuditLog> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
