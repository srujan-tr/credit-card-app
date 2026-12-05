package com.zbank.creditcheck.service;

import com.zbank.common.events.CreditCheckRequestedEvent;
import com.zbank.common.events.CreditScoreResultEvent;
import com.zbank.common.kafka.KafkaTopics;
import com.zbank.creditcheck.client.CreditBureauClient;
import com.zbank.creditcheck.repository.CreditCheckRecordRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@ActiveProfiles("test")
class CreditCheckProcessorTest {

    @Autowired
    private CreditCheckProcessor processor;

    @Autowired
    private CreditCheckRecordRepository repository;

    @MockitoBean
    private CreditBureauClient bureauClient;

    @MockitoBean
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Test
    void persistsAndPublishesCalculatedCreditScoreWhenBureauMisses() {
        UUID appId = UUID.randomUUID();
        UUID custId = UUID.randomUUID();
        var request = new CreditCheckRequestedEvent(
                appId, "APP100001", custId, "John Doe", "john@example.com",
                "PASSPORT", "P1234567", BigDecimal.valueOf(75_000), 1, Instant.now());

        when(bureauClient.fetchCreditScore("PASSPORT", "P1234567")).thenReturn(Optional.empty());

        CreditScoreResultEvent result = processor.handleCreditCheckRequest(request);

        assertThat(result.creditScore()).isEqualTo(150);
        assertThat(result.scoreSource()).isEqualTo("CALCULATED");
        assertThat(repository.findByApplicationId(appId)).isPresent();

        ArgumentCaptor<CreditScoreResultEvent> captor = ArgumentCaptor.forClass(CreditScoreResultEvent.class);
        verify(kafkaTemplate).send(eq(KafkaTopics.CREDIT_SCORE_RESULTS), eq(appId.toString()), captor.capture());
        assertThat(captor.getValue().creditScore()).isEqualTo(150);
    }

    @Test
    void usesExternalBureauScoreWhenPresent() {
        UUID appId = UUID.randomUUID();
        UUID custId = UUID.randomUUID();
        var request = new CreditCheckRequestedEvent(
                appId, "APP100002", custId, "Alice Bureau", "alice@example.com",
                "PASSPORT", "BUREAU500", BigDecimal.valueOf(40_000), 0, Instant.now());

        when(bureauClient.fetchCreditScore("PASSPORT", "BUREAU500")).thenReturn(Optional.of(500));

        CreditScoreResultEvent result = processor.handleCreditCheckRequest(request);

        assertThat(result.creditScore()).isEqualTo(500);
        assertThat(result.scoreSource()).isEqualTo("EXTERNAL_BUREAU");
        assertThat(repository.findByApplicationId(appId)).get()
                .extracting(r -> r.getCreditScore())
                .isEqualTo(500);
    }
}
