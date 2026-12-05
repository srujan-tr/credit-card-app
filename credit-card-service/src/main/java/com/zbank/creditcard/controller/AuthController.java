package com.zbank.creditcard.controller;

import com.zbank.creditcard.exception.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final JwtEncoder jwtEncoder;
    private final String expectedUsername;
    private final String expectedPassword;
    private final long ttlSeconds;

    public record TokenRequest(@NotBlank String username, @NotBlank String password) {}
    public record TokenResponse(String accessToken, String tokenType, Instant expiresAt) {}

    public AuthController(JwtEncoder jwtEncoder,
                          @Value("${security.auth.username}") String expectedUsername,
                          @Value("${security.auth.password}") String expectedPassword,
                          @Value("${security.jwt.ttl-seconds:3600}") long ttlSeconds) {
        this.jwtEncoder = jwtEncoder;
        this.expectedUsername = expectedUsername;
        this.expectedPassword = expectedPassword;
        this.ttlSeconds = ttlSeconds;
    }

    @PostMapping("/token")
    public TokenResponse token(@Valid @RequestBody TokenRequest request) {
        if (!expectedUsername.equals(request.username()) || !expectedPassword.equals(request.password())) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(ttlSeconds);
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("zbank-credit-card-service")
                .subject(request.username())
                .claim("scope", "ROLE_USER")
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        String jwt = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(jwt, "Bearer", expiresAt);
    }
}
