package com.zbank.creditcard.controller;

import com.zbank.creditcard.domain.AuditLog;
import com.zbank.creditcard.dto.ApplicationDtos.CustomerCardsResponse;
import com.zbank.creditcard.dto.ApplicationDtos.CustomerDetailsResponse;
import com.zbank.creditcard.service.CreditCardWorkflowService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
public class CustomerController {

    private final CreditCardWorkflowService workflowService;

    public CustomerController(CreditCardWorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @GetMapping("/api/v1/customers/{customerId}/cards")
    public CustomerCardsResponse cards(@PathVariable UUID customerId) {
        return workflowService.getCustomerCards(customerId);
    }

    @GetMapping({"/api/v2/customers/{customerId}", "/api/v1/customers/{customerId}"})
    public CustomerDetailsResponse details(@PathVariable UUID customerId) {
        return workflowService.getCustomerDetails(customerId);
    }

    @GetMapping("/api/v1/customers/{customerId}/audit-logs")
    public List<AuditLog> auditLogs(@PathVariable UUID customerId) {
        return workflowService.getCustomerAuditLogs(customerId);
    }
}
