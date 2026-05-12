package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.response.auth.VerifyEmailResponse;
import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserToken;
import com.ga.gatekeeper.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserTokenService userTokenService;

    @Mock
    private EmailService emailService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private EmailVerificationService emailVerificationService;

    @BeforeEach
    void setUp() {
        emailVerificationService = new EmailVerificationService(
                userRepository,
                userTokenService,
                emailService,
                eventPublisher
        );
    }

    @Test
    @DisplayName("Should verify email, persist user, and mark token used")
    void shouldVerifyEmail() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setEmailVerified(false);

        UserToken userToken = new UserToken();
        userToken.setUser(user);

        when(userTokenService.validateToken("raw-token", TokenType.EMAIL_VERIFICATION)).thenReturn(userToken);

        VerifyEmailResponse response = emailVerificationService.verifyEmail("raw-token");

        assertThat(user.isEmailVerified()).isTrue();
        assertThat(response.message()).isEqualTo("Your email has been verified. You can now log in.");
        verify(userRepository).save(user);
        verify(userTokenService).markUsed(userToken);
    }

    @Test
    @DisplayName("Should no-op resend for unknown email")
    void shouldNoOpResendForUnknownEmail() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        emailVerificationService.resendVerification("unknown@example.com");

        verify(userTokenService, never()).issueToken(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("Should no-op resend when email is already verified")
    void shouldNoOpResendWhenAlreadyVerified() {
        User user = new User();
        user.setEmail("verified@example.com");
        user.setEmailVerified(true);
        when(userRepository.findByEmail("verified@example.com")).thenReturn(Optional.of(user));

        emailVerificationService.resendVerification("verified@example.com");

        verify(userTokenService, never()).issueToken(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("Should reissue token and publish send email event for unverified user")
    void shouldResendVerificationForUnverifiedUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setFullName("Test User");
        user.setEmailVerified(false);

        UserToken persistedToken = new UserToken();
        EmailMessage emailMessage = new EmailMessage(
                "user@example.com",
                "Verify your Gatekeeper account",
                "mail/email-verification",
                Map.of("name", "Test User", "verificationLink", "http://localhost:8085/api/auth/verify-email?token=new-raw")
        );

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(userTokenService.issueToken(user, TokenType.EMAIL_VERIFICATION))
                .thenReturn(new UserTokenService.IssuedToken("new-raw", persistedToken));
        when(emailService.forTokenEmail(
                "user@example.com",
                "Test User",
                TokenType.EMAIL_VERIFICATION,
                "new-raw"
        )).thenReturn(emailMessage);

        emailVerificationService.resendVerification("user@example.com");

        verify(userTokenService).issueToken(user, TokenType.EMAIL_VERIFICATION);

        ArgumentCaptor<SendEmailEvent> eventCaptor = ArgumentCaptor.forClass(SendEmailEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().message()).isEqualTo(emailMessage);
    }
}
