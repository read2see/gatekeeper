package com.ga.gatekeeper.event.listener;

import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.service.EmailService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EmailEventListener {

    private final EmailService emailService;

    public EmailEventListener(EmailService emailService) {
        this.emailService = emailService;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleSendEmail(SendEmailEvent event) {
        emailService.send(event.message());
    }
}
