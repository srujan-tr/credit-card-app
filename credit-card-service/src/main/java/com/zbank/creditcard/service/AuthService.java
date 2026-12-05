package com.zbank.creditcard.service;

import com.zbank.creditcard.domain.AppUser;
import com.zbank.creditcard.dto.AuthRequest;
import com.zbank.creditcard.dto.AuthTokenResponse;
import com.zbank.creditcard.exception.BusinessException;
import com.zbank.creditcard.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class AuthService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final long ttlSeconds;

    public AuthService(AppUserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtEncoder jwtEncoder,
                       @Value("${security.jwt.ttl-seconds:3600}") long ttlSeconds) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.ttlSeconds = ttlSeconds;
    }

    @Transactional
    public AuthTokenResponse register(AuthRequest request) {
        if (userRepository.existsByUsernameIgnoreCase(request.username().trim())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Username already registered");
        }
        AppUser saved = userRepository.save(new AppUser(
                request.username(),
                passwordEncoder.encode(request.password()),
                "ROLE_USER"
        ));
        return issueToken(saved);
    }

    @Transactional(readOnly = true)
    public AuthTokenResponse authenticate(AuthRequest request) {
        AppUser user = userRepository.findByUsernameIgnoreCase(request.username().trim())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));
        return issueToken(user);
    }

    private AuthTokenResponse issueToken(AppUser user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(ttlSeconds);
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("zbank-credit-card-service")
                .subject(user.getUsername())
                .claim("scope", user.getRole())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AuthTokenResponse(token, "Bearer", expiresAt, user.getUsername(), user.getRole());
    }
}
