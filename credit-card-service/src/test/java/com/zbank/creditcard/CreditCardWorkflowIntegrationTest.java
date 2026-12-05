package com.zbank.creditcard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.common.events.CreditCheckRequestedEvent;
import com.zbank.common.events.CreditScoreResultEvent;
import com.zbank.common.kafka.KafkaTopics;
import com.zbank.creditcard.domain.DocumentType;
import com.zbank.creditcard.domain.EmploymentType;
import com.zbank.creditcard.dto.CardDtos.ApplyCardRequest;
import com.zbank.creditcard.dto.CardDtos.FirstTimeLoginRequest;
import com.zbank.creditcard.dto.CreateApplicationRequest;
import com.zbank.creditcard.repository.AuditLogRepository;
import com.zbank.creditcard.service.CreditCardWorkflowService;
import org.junit.jupiter.api.Test;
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

    @Autowired
    private AuditLogRepository auditLogRepository;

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

        // Simulate credit-check-service returning score 500 via Kafka
        workflowService.handleCreditScoreResult(new CreditScoreResultEvent(
                appId, appNumber, customerId, "John Doe", "john.lifecycle@example.com", 500, "CALCULATED", Instant.now()));

        // GET /api/v1/applications/{appId}
        mockMvc.perform(get("/api/v1/applications/{id}", appId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditScore").value(500))
                .andExpect(jsonPath("$.card.cardType").value("PLATINUM"))
                .andExpect(jsonPath("$.card.creditLimit").value(40000));

        // GET /api/v2/customers/{customerId}
        mockMvc.perform(get("/api/v2/customers/{id}", customerId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentNumberMasked").value("****4567"));

        // POST /api/v1/applycard/
        String applyBody = mockMvc.perform(post("/api/v1/applycard/")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplyCardRequest(appId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationStatus").value("CARD_ISSUED"))
                .andExpect(jsonPath("$.cardType").value("PLATINUM"))
                .andReturn().getResponse().getContentAsString();

        JsonNode applyJson = objectMapper.readTree(applyBody);
        String cardNumber = applyJson.get("cardNumber").asText();
        String firstTimePin = applyJson.get("firstTimePin").asText();
        String newPin = firstTimePin.equals("5678") ? "9012" : "5678";

        // POST /auth/first-time-login rejects wrong documentId
        mockMvc.perform(post("/auth/first-time-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new FirstTimeLoginRequest(cardNumber, firstTimePin, "WRONGDOC", newPin, newPin))))
                .andExpect(status().isUnauthorized());

        // POST /auth/first-time-login succeeds and audits PIN_GENERATED
        mockMvc.perform(post("/auth/first-time-login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new FirstTimeLoginRequest(cardNumber, firstTimePin, "P1234567", newPin, newPin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.auditEvent").value("PIN_GENERATED"));

        // GET /api/v1/customers/{customerId}/cards shows ACTIVE card
        mockMvc.perform(get("/api/v1/customers/{id}/cards", customerId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCards").value(1))
                .andExpect(jsonPath("$.cards[0].status").value("ACTIVE"));

        assertThat(auditLogRepository.findByCustomerIdOrderByCreatedAtDesc(customerId))
                .anyMatch(a -> "PIN_GENERATED".equals(a.getEventType()));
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

        mockMvc.perform(get("/api/v1/applications/{id}", appId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationStatus").value("ADDITIONAL_DOCUMENTS_REQUIRED"))
                .andExpect(jsonPath("$.creditScore").value(50));

        mockMvc.perform(post("/api/v1/applycard")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ApplyCardRequest(appId))))
                .andExpect(status().isBadRequest());
    }
}
