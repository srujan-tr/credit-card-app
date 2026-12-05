package com.zbank.notification.controller;

import com.zbank.notification.domain.NotificationRecord;
import com.zbank.notification.service.NotificationHandler;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationHandler handler;

    public NotificationController(NotificationHandler handler) {
        this.handler = handler;
    }

    @GetMapping("/application/{applicationId}")
    public List<NotificationRecord> byApplication(@PathVariable UUID applicationId) {
        return handler.findByApplicationId(applicationId);
    }

    @GetMapping("/customer/{customerId}")
    public List<NotificationRecord> byCustomer(@PathVariable UUID customerId) {
        return handler.findByCustomerId(customerId);
    }
}
