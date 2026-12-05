package com.zbank.notification.repository;

import com.zbank.notification.domain.NotificationRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<NotificationRecord, UUID> {
    List<NotificationRecord> findByApplicationIdOrderByCreatedAtDesc(UUID applicationId);
    List<NotificationRecord> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
