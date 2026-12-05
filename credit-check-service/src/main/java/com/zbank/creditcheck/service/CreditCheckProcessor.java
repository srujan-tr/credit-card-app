package com.zbank.creditcheck.service;

import com.zbank.common.events.CreditCheckRequestedEvent;
import com.zbank.common.events.CreditScoreResultEvent;
import com.zbank.common.kafka.KafkaTopics;
import com.zbank.creditcheck.client.CreditBureauClient;
import com.zbank.creditcheck.domain.CreditCheckRecord;
import com.zbank.creditcheck.repository.CreditCheckRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class CreditCheckProcessor {

    private static final Logger log = LoggerFactory.getLogger(CreditCheckProcessor.class);

    private final CreditBureauClient bureauClient;
    private final CreditScoreCalculator calculator;
    private final CreditCheckRecordRepository repository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public CreditCheckProcessor(CreditBureauClient bureauClient,
                                CreditScoreCalculator calculator,
                                CreditCheckRecordRepository repository,
                                KafkaTemplate<String, Object> kafkaTemplate) {
        this.bureauClient = bureauClient;
        this.calculator = calculator;
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @KafkaListener(topics = KafkaTopics.CREDIT_CHECK_REQUESTS, groupId = "${spring.kafka.consumer.group-id}")
    @Transactional
    public CreditScoreResultEvent handleCreditCheckRequest(CreditCheckRequestedEvent event) {
        log.info("Processing credit check for application {} ({})", event.applicationId(), event.applicationNumber());

        Optional<Integer> externalScore = bureauClient.fetchCreditScore(event.documentType(), event.documentNumber());
        var evaluation = calculator.evaluate(
                externalScore,
                new CreditScoreCalculator.ApplicantProfile(event.annualSalary(), event.existingCreditCardCount())
        );

        Instant now = Instant.now();
        CreditCheckRecord record = repository.findByApplicationId(event.applicationId())
                .orElseGet(() -> repository.save(new CreditCheckRecord(
                        event.applicationId(),
                        event.customerId(),
                        event.annualSalary(),
                        event.existingCreditCardCount(),
                        evaluation.score(),
                        evaluation.source(),
                        now
                )));

        CreditScoreResultEvent resultEvent = new CreditScoreResultEvent(
                event.applicationId(),
                event.applicationNumber(),
                event.customerId(),
                event.customerName(),
                event.customerEmail(),
                record.getCreditScore(),
                record.getScoreSource(),
                record.getCalculatedAt()
        );

        kafkaTemplate.send(KafkaTopics.CREDIT_SCORE_RESULTS, event.applicationId().toString(), resultEvent);
        log.info("Published credit score {} ({}) for application {}", record.getCreditScore(), record.getScoreSource(), event.applicationId());
        return resultEvent;
    }

    @Transactional(readOnly = true)
    public Optional<CreditCheckRecord> findByApplicationId(UUID applicationId) {
        return repository.findByApplicationId(applicationId);
    }
}
