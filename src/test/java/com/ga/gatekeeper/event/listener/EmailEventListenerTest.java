package com.ga.gatekeeper.event.listener;

import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class EmailEventListenerTest {

    @Mock
    private EmailService emailService;

    private EmailEventListener listener;

    @BeforeEach
    void setUp() {
        listener = new EmailEventListener(emailService);
    }

    @Test
    @DisplayName("Should delegate send email event to EmailService")
    void shouldDelegateToEmailService() {
        EmailMessage message = new EmailMessage(
                "user@example.com",
                "Verify your Gatekeeper account",
                "mail/email-verification",
                Map.of("name", "Alex", "verificationLink", "http://localhost:8085/api/auth/verify-email?token=abc")
        );

        listener.handleSendEmail(new SendEmailEvent(message));

        verify(emailService).send(message);
    }
}
