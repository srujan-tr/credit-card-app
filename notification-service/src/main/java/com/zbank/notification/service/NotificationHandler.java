package com.zbank.notification.service;

import com.zbank.common.events.CreditScoreResultEvent;
import com.zbank.common.events.NotificationEvent;
import com.zbank.common.kafka.KafkaTopics;
import com.zbank.notification.domain.NotificationRecord;
import com.zbank.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationHandler {

    private static final Logger log = LoggerFactory.getLogger(NotificationHandler.class);

    private final NotificationRepository repository;

    public NotificationHandler(NotificationRepository repository) {
        this.repository = repository;
    }

    @KafkaListener(topics = KafkaTopics.CREDIT_SCORE_RESULTS, groupId = "${spring.kafka.consumer.group-id}")
    @Transactional
    public NotificationRecord handleCreditScoreResult(CreditScoreResultEvent event) {
        String subject = "Z Bank Credit Score Update - " + event.applicationNumber();
        String body = String.format(
                "Hello %s, your credit check for application %s is complete. Credit Score: %d (source: %s).",
                event.customerName(), event.applicationNumber(), event.creditScore(), event.scoreSource());

        NotificationRecord saved = repository.save(new NotificationRecord(
                event.applicationId(),
                event.customerId(),
                event.customerEmail(),
                "CREDIT_SCORE_UPDATED",
                subject,
                body,
                "SENT",
                Instant.now()
        ));

        log.info("Dispatched notification [{}] to {}: {}", saved.getEventType(), saved.getRecipientEmail(), saved.getSubject());
        return saved;
    }

    @KafkaListener(topics = KafkaTopics.NOTIFICATION_EVENTS, groupId = "${spring.kafka.consumer.group-id}")
    @Transactional
    public NotificationRecord handleNotificationEvent(NotificationEvent event) {
        NotificationRecord saved = repository.save(new NotificationRecord(
                event.applicationId(),
                event.customerId(),
                event.recipientEmail(),
                event.eventType(),
                event.subject(),
                event.message(),
                "SENT",
                Instant.now()
        ));

        log.info("Dispatched notification [{}] to {}: {}", saved.getEventType(), saved.getRecipientEmail(), saved.getSubject());
        return saved;
    }

    @Transactional(readOnly = true)
    public List<NotificationRecord> findByApplicationId(UUID applicationId) {
        return repository.findByApplicationIdOrderByCreatedAtDesc(applicationId);
    }

    @Transactional(readOnly = true)
    public List<NotificationRecord> findByCustomerId(UUID customerId) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }
}
