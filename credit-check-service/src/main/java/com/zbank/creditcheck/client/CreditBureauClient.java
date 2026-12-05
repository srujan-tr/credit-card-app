package com.zbank.creditcheck.client;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

@Component
public class CreditBureauClient {

    private static final Logger log = LoggerFactory.getLogger(CreditBureauClient.class);

    private final RestClient restClient;
    private final JwtEncoder jwtEncoder;

    public record BureauScoreDto(Integer creditScore) {}

    public CreditBureauClient(
            @Value("${bureau.base-url}") String baseUrl,
            @Value("${security.jwt.secret}") String jwtSecret) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        SecretKeySpec key = new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.jwtEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    public Optional<Integer> fetchCreditScore(String documentType, String documentNumber) {
        try {
            BureauScoreDto dto = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/v1/bureau/credit-scores/lookup")
                            .queryParam("documentType", documentType)
                            .queryParam("documentNumber", documentNumber)
                            .build())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + issueServiceToken())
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

    private String issueServiceToken() {
        Instant now = Instant.now();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("credit-check-service")
                .subject("credit-check-service")
                .claim("scope", "ROLE_SERVICE")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
