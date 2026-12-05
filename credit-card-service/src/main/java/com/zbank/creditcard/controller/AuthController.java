package com.zbank.creditcard.controller;

import com.zbank.creditcard.dto.AuthRequest;
import com.zbank.creditcard.dto.AuthTokenResponse;
import com.zbank.creditcard.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthTokenResponse register(@Valid @RequestBody AuthRequest request) {
        return authService.register(request);
    }

    @PostMapping("/token")
    public AuthTokenResponse token(@Valid @RequestBody AuthRequest request) {
        return authService.authenticate(request);
    }
}
