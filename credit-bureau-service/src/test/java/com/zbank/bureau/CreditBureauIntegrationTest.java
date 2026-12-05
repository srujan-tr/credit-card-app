package com.zbank.bureau;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zbank.bureau.dto.CreditBureauUpsertRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CreditBureauIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void rejectsUnauthenticatedLookup() throws Exception {
        mockMvc.perform(get("/api/v1/bureau/credit-scores/lookup")
                        .param("documentType", "PASSPORT")
                        .param("documentNumber", "P9999999"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void upsertsAndLooksUpCreditScore() throws Exception {
        var req = new CreditBureauUpsertRequest("PASSPORT", "P7777777", "jane@example.com", 500);

        mockMvc.perform(post("/api/v1/bureau/credit-scores")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.creditScore").value(500));

        mockMvc.perform(get("/api/v1/bureau/credit-scores/lookup")
                        .with(jwt())
                        .param("documentType", "passport")
                        .param("documentNumber", "p7777777"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.creditScore").value(500))
                .andExpect(jsonPath("$.documentNumber").value("P7777777"));
    }

    @Test
    void returnsNotFoundWhenNoScoreExists() throws Exception {
        mockMvc.perform(get("/api/v1/bureau/credit-scores/lookup")
                        .with(jwt())
                        .param("documentType", "PASSPORT")
                        .param("documentNumber", "UNKNOWN999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void validatesInvalidRequestPayload() throws Exception {
        var invalid = new CreditBureauUpsertRequest("", "12", "bad-email", 1200);

        mockMvc.perform(post("/api/v1/bureau/credit-scores")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.documentType").exists())
                .andExpect(jsonPath("$.fieldErrors.creditScore").exists());
    }
}
