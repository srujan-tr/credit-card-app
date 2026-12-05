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

    @GetMapping
    public List<NotificationRecord> list(@RequestParam(required = false) UUID applicationId) {
        return applicationId != null ? handler.findByApplicationId(applicationId) : handler.findAll();
    }
}
