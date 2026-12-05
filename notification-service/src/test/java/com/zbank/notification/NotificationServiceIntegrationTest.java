package com.zbank.notification;

import com.zbank.common.events.CreditScoreResultEvent;
import com.zbank.common.events.NotificationEvent;
import com.zbank.notification.service.NotificationHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationServiceIntegrationTest {

    @Autowired
    private NotificationHandler handler;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void persistsNotificationFromCreditScoreResultAndExposesViaJwtProtectedApi() throws Exception {
        UUID appId = UUID.randomUUID();
        UUID custId = UUID.randomUUID();

        handler.handleCreditScoreResult(new CreditScoreResultEvent(
                appId, "APP100001", custId, "John Doe", "john@example.com", 150, "CALCULATED", Instant.now()));

        handler.handleNotificationEvent(new NotificationEvent(
                appId, custId, "john@example.com", "CARD_ISSUED",
                "Card Issued", "VISA card allocated with $10000 limit", Instant.now()));

        assertThat(handler.findByApplicationId(appId)).hasSize(2);

        mockMvc.perform(get("/api/v1/notifications/application/{id}", appId))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/notifications/application/{id}", appId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }
}
