package com.zbank.creditcard.controller;

import com.zbank.creditcard.dto.ApplicationDtos.*;
import com.zbank.creditcard.dto.CardDtos.*;
import com.zbank.creditcard.dto.CreateApplicationRequest;
import com.zbank.creditcard.service.CreditCardWorkflowService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
public class CreditCardController {

    private final CreditCardWorkflowService workflowService;

    public CreditCardController(CreditCardWorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping("/api/v1/applications")
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationSubmitResponse submitApplication(@Valid @RequestBody CreateApplicationRequest request) {
        return workflowService.submitApplication(request);
    }

    @GetMapping("/api/v1/applications/{appId}")
    public ApplicationDetailsResponse getApplication(@PathVariable UUID appId) {
        return workflowService.getApplicationDetails(appId);
    }

    @GetMapping("/api/v1/customers/{customerId}/cards")
    public CustomerCardsResponse getCustomerCards(@PathVariable UUID customerId) {
        return workflowService.getCustomerCards(customerId);
    }

    @GetMapping("/api/v2/customers/{customerId}")
    public CustomerDetailsResponse getCustomer(@PathVariable UUID customerId) {
        return workflowService.getCustomerDetails(customerId);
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
