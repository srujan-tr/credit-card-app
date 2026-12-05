package com.zbank.creditcard.controller;

import com.zbank.creditcard.dto.ApplicationDtos.*;
import com.zbank.creditcard.dto.CreateApplicationRequest;
import com.zbank.creditcard.service.CreditCardWorkflowService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/applications")
public class ApplicationController {

    private final CreditCardWorkflowService workflowService;

    public ApplicationController(CreditCardWorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationSubmitResponse submit(@Valid @RequestBody CreateApplicationRequest request) {
        return workflowService.submitApplication(request);
    }

    @GetMapping("/{appId}")
    public ApplicationDetailsResponse details(@PathVariable UUID appId) {
        return workflowService.getApplicationDetails(appId);
    }

    @GetMapping("/{appId}/status")
    public ApplicationStatusResponse status(@PathVariable UUID appId) {
        return workflowService.getApplicationStatus(appId);
    }
}
