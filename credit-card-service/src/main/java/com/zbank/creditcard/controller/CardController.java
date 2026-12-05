package com.zbank.creditcard.controller;

import com.zbank.creditcard.dto.CardDtos.*;
import com.zbank.creditcard.service.CreditCardWorkflowService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
public class CardController {

    private final CreditCardWorkflowService workflowService;

    public CardController(CreditCardWorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping({"/api/v1/applycard", "/api/v1/applycard/"})
    public ApplyCardResponse applyCard(@Valid @RequestBody ApplyCardRequest request) {
        return workflowService.applyCard(request);
    }

    @PostMapping("/auth/first-time-login")
    public FirstTimeLoginResponse firstTimeLogin(@Valid @RequestBody FirstTimeLoginRequest request) {
        return workflowService.firstTimeLogin(request);
    }
}
