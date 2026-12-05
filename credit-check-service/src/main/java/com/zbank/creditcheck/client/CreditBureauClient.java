package com.zbank.creditcheck.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.Optional;

@Component
public class CreditBureauClient {

    private static final Logger log = LoggerFactory.getLogger(CreditBureauClient.class);

    private final RestClient restClient;

    public record BureauScoreDto(Integer creditScore) {}

    public CreditBureauClient(@Value("${bureau.base-url}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public Optional<Integer> fetchCreditScore(String documentType, String documentNumber) {
        try {
            BureauScoreDto dto = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v1/bureau/credit-scores/lookup")
                            .queryParam("documentType", documentType)
                            .queryParam("documentNumber", documentNumber)
                            .build())
                    .retrieve()
                    .body(BureauScoreDto.class);
            return Optional.ofNullable(dto).map(BureauScoreDto::creditScore);
        } catch (HttpClientErrorException.NotFound ex) {
            log.info("No external bureau credit score found for {}:{}", documentType, documentNumber);
            return Optional.empty();
        } catch (Exception ex) {
            log.warn("External credit bureau call failed ({}), falling back to rule calculation", ex.getMessage());
            return Optional.empty();
        }
    }
}
