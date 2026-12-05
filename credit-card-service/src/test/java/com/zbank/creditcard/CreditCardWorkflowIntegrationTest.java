package com.zbank.creditcard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.common.events.CreditCheckRequestedEvent;
import com.zbank.common.events.CreditScoreResultEvent;
import com.zbank.common.events.NotificationEvent;
import com.zbank.common.kafka.KafkaTopics;
import com.zbank.creditcard.domain.DocumentType;
import com.zbank.creditcard.domain.EmploymentType;
import com.zbank.creditcard.dto.CardDtos.ApplyCardRequest;
import com.zbank.creditcard.dto.CardDtos.FirstTimeLoginRequest;
import com.zbank.creditcard.dto.CreateApplicationRequest;
import com.zbank.creditcard.service.CreditCardWorkflowService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CreditCardWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CreditCardWorkflowService workflowService;

    @MockitoBean
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Test
    void validatesMandatoryAndFormatFields() throws Exception {
        var invalid = new CreateApplicationRequest(
                new CreateApplicationRequest.CustomerInput("J", "D", "not-an-email", "123", LocalDate.now().plusDays(1)),
                new CreateApplicationRequest.EmploymentInput("", null, BigDecimal.ZERO, "US"),
                new CreateApplicationRequest.IdentityDocumentInput(null, "12"),
                -1
        );

        mockMvc.perform(post("/api/v1/applications")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isNotEmpty());
    }

    @Test
    void runsFullApprovedApplicationAllocationAndFirstTimeLoginLifecycle() throws Exception {
        var req = new CreateApplicationRequest(
                new CreateApplicationRequest.CustomerInput("John", "Doe", "john.lifecycle@example.com", "9876543210", LocalDate.of(1995, 5, 10)),
                new CreateApplicationRequest.EmploymentInput("ABC Technologies", EmploymentType.SALARIED, BigDecimal.valueOf(250_000), "USD"),
                new CreateApplicationRequest.IdentityDocumentInput(DocumentType.PASSPORT, "P1234567"),
                1
        );

        String submitBody = mockMvc.perform(post("/api/v1/applications")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.applicationStatus").value("CREDIT_CHECK_IN_PROGRESS"))
                .andReturn().getResponse().getContentAsString();

        JsonNode submitJson = objectMapper.readTree(submitBody);
        UUID appId = UUID.fromString(submitJson.get("applicationId").asText());
        UUID customerId = UUID.fromString(submitJson.get("customerId").asText());
        String appNumber = submitJson.get("applicationNumber").asText();

        verify(kafkaTemplate).send(eq(KafkaTopics.CREDIT_CHECK_REQUESTS), eq(appId.toString()), any(CreditCheckRequestedEvent.class));

        // Simulate credit-check-service publishing score 500 back via Kafka
        workflowService.handleCreditScoreResult(new CreditScoreResultEvent(
                appId, appNumber, customerId, "John Doe", "john.lifecycle@example.com", 500, "CALCULATED", Instant.now()));

        // Capture card number and first-time PIN emitted in notification event
        ArgumentCaptor<Object> notifCaptor = ArgumentCaptor.forClass(Object.class);
        verify(kafkaTemplate, atLeastOnce()).send(eq(KafkaTopics.NOTIFICATION_EVENTS), eq(appId.toString()), notifCaptor.capture());
        NotificationEvent issuedNotif = notifCaptor.getAllValues().stream()
                .filter(NotificationEvent.class::isInstance)
                .map(NotificationEvent.class::cast)
                .filter(n -> "CARD_ISSUED".equals(n.eventType()))
                .findFirst().orElseThrow();

        String cardNumber = extractValue(issuedNotif.message(), "CardNumber");
        String firstTimePin = extractValue(issuedNotif.message(), "FirstTimePin");
        assertThat(cardNumber).matches("^[0-9]{16}$");
        assertThat(firstTimePin).matches("^[0-9]{4}$");

        // Verify GET /api/v1/applications/{appId}
        mockMvc.perform(get("/api/v1/applications/{id}", appId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditScore").value(500))
                .andExpect(jsonPath("$.card.cardType").value("PLATINUM"))
                .andExpect(jsonPath("$.card.creditLimit").value(40000));

        // Verify GET /api/v2/customers/{customerId}
        mockMvc.perform(get("/api/v2/customers/{id}", customerId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identityDocument.documentNumberMasked").value("****4567"));

        // Verify POST /api/v1/applycard/
        mockMvc.perform(post("/api/v1/applycard/")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplyCardRequest(appId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationStatus").value("CARD_ISSUED"))
                .andExpect(jsonPath("$.card.cardType").value("PLATINUM"));

        // Verify POST /auth/first-time-login rejects wrong documentId
        String newPin = firstTimePin.equals("5678") ? "9012" : "5678";
        mockMvc.perform(post("/auth/first-time-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new FirstTimeLoginRequest(cardNumber, firstTimePin, "WRONGDOC", newPin, newPin))))
                .andExpect(status().isUnauthorized());

        // Verify POST /auth/first-time-login succeeds and audits PIN_GENERATED
        mockMvc.perform(post("/auth/first-time-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new FirstTimeLoginRequest(cardNumber, firstTimePin, "P1234567", newPin, newPin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.auditEvent").value("PIN_GENERATED"));

        // Verify GET /api/v1/customers/{customerId}/cards shows ACTIVE card
        mockMvc.perform(get("/api/v1/customers/{id}/cards", customerId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCards").value(1))
                .andExpect(jsonPath("$.cards[0].status").value("ACTIVE"));

        // Verify audit logs contain PIN_GENERATED
        mockMvc.perform(get("/api/v1/customers/{id}/audit-logs", customerId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventType").value("PIN_GENERATED"));
    }

    @Test
    void requestsAdditionalDocumentsWhenScoreIs50() throws Exception {
        var req = new CreateApplicationRequest(
                new CreateApplicationRequest.CustomerInput("Low", "Income", "low.income@example.com", "9123456780", LocalDate.of(1998, 3, 15)),
                new CreateApplicationRequest.EmploymentInput("Small Co", EmploymentType.SALARIED, BigDecimal.valueOf(30_000), "USD"),
                new CreateApplicationRequest.IdentityDocumentInput(DocumentType.PASSPORT, "P0000050"),
                0
        );

        String body = mockMvc.perform(post("/api/v1/applications")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        JsonNode json = objectMapper.readTree(body);
        UUID appId = UUID.fromString(json.get("applicationId").asText());
        UUID customerId = UUID.fromString(json.get("customerId").asText());

        workflowService.handleCreditScoreResult(new CreditScoreResultEvent(
                appId, json.get("applicationNumber").asText(), customerId, "Low Income", "low.income@example.com",
                50, "CALCULATED", Instant.now()));

        mockMvc.perform(get("/api/v1/applications/{id}/status", appId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationStatus").value("ADDITIONAL_DOCUMENTS_REQUIRED"))
                .andExpect(jsonPath("$.creditScore").value(50));

        mockMvc.perform(post("/api/v1/applycard")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplyCardRequest(appId))))
                .andExpect(status().isBadRequest());
    }

    private String extractValue(String message, String key) {
        for (String part : message.split("\\|")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equals(key)) {
                return kv[1];
            }
        }
        throw new IllegalArgumentException("Key not found: " + key);
    }
}
