package com.ttncrm.notification.web;

import com.ttncrm.notification.application.EmailOutboxService;
import com.ttncrm.notification.application.EmailOutboxService.EmailOutboxResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications/email-outbox")
public class EmailOutboxController {

    private final EmailOutboxService outboxService;

    public EmailOutboxController(EmailOutboxService outboxService) {
        this.outboxService = outboxService;
    }

    @GetMapping
    public List<EmailOutboxResponse> list() {
        return outboxService.listForCurrentTenant();
    }
}
