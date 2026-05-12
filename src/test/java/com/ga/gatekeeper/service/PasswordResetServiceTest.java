package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.response.auth.ResetPasswordResponse;
import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.exception.AlreadyUsedTokenException;
import com.ga.gatekeeper.exception.ExpiredTokenException;
import com.ga.gatekeeper.exception.InvalidTokenException;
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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserTokenService userTokenService;

    @Mock
    private EmailService emailService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private PasswordEncoder passwordEncoder;

    private PasswordResetService passwordResetService;

    @BeforeEach
    void setUp() {
        passwordResetService = new PasswordResetService(
                userRepository,
                userTokenService,
                emailService,
                eventPublisher,
                passwordEncoder
        );
    }

    @Test
    @DisplayName("Should issue token and publish send email event for active user")
    void shouldSendResetEmailForActiveUser() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setFullName("Test User");
        user.setActive(true);

        UserToken persistedToken = new UserToken();
        EmailMessage emailMessage = new EmailMessage(
                "user@example.com",
                "Reset your Gatekeeper password",
                "mail/password-reset",
                Map.of("name", "Test User", "resetLink", "http://localhost:3000/reset-password?token=raw-token")
        );

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(userTokenService.issueToken(user, TokenType.PASSWORD_RESET))
                .thenReturn(new UserTokenService.IssuedToken("raw-token", persistedToken));
        when(emailService.forTokenEmail(
                "user@example.com",
                "Test User",
                TokenType.PASSWORD_RESET,
                "raw-token"
        )).thenReturn(emailMessage);

        passwordResetService.requestReset("user@example.com");

        verify(userTokenService).issueToken(user, TokenType.PASSWORD_RESET);

        ArgumentCaptor<SendEmailEvent> eventCaptor = ArgumentCaptor.forClass(SendEmailEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().message()).isEqualTo(emailMessage);
    }

    @Test
    @DisplayName("Should no-op reset request for unknown email")
    void shouldNoOpResetRequestForUnknownEmail() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        passwordResetService.requestReset("unknown@example.com");

        verify(userTokenService, never()).issueToken(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("Should no-op reset request when user is inactive")
    void shouldNoOpResetRequestWhenUserInactive() {
        User user = new User();
        user.setEmail("inactive@example.com");
        user.setActive(false);
        when(userRepository.findByEmail("inactive@example.com")).thenReturn(Optional.of(user));

        passwordResetService.requestReset("inactive@example.com");

        verify(userTokenService, never()).issueToken(any(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("Should reset password with valid token, persist hash, and mark token used")
    void shouldResetPasswordWithValidToken() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
        user.setPassword("old-hashed-password");

        UserToken userToken = new UserToken();
        userToken.setUser(user);

        when(userTokenService.validateToken("raw-token", TokenType.PASSWORD_RESET)).thenReturn(userToken);
        when(passwordEncoder.encode("new-password456")).thenReturn("new-hashed-password");
        when(userRepository.save(user)).thenReturn(user);

        ResetPasswordResponse response = passwordResetService.resetPassword("raw-token", "new-password456");

        assertThat(response.message()).isEqualTo("Your password has been reset. You can now log in.");
        assertThat(user.getPassword()).isEqualTo("new-hashed-password");
        verify(userRepository).save(user);
        verify(userTokenService).markUsed(userToken);
    }

    @Test
    @DisplayName("Should reject reset with invalid token")
    void shouldRejectResetWithInvalidToken() {
        when(userTokenService.validateToken("bad-token", TokenType.PASSWORD_RESET))
                .thenThrow(new InvalidTokenException());

        assertThatThrownBy(() -> passwordResetService.resetPassword("bad-token", "new-password456"))
                .isInstanceOf(InvalidTokenException.class);

        verify(userRepository, never()).save(any(User.class));
        verify(userTokenService, never()).markUsed(any(UserToken.class));
    }

    @Test
    @DisplayName("Should reject reset with expired token")
    void shouldRejectResetWithExpiredToken() {
        when(userTokenService.validateToken("expired-token", TokenType.PASSWORD_RESET))
                .thenThrow(new ExpiredTokenException());

        assertThatThrownBy(() -> passwordResetService.resetPassword("expired-token", "new-password456"))
                .isInstanceOf(ExpiredTokenException.class);

        verify(userRepository, never()).save(any(User.class));
        verify(userTokenService, never()).markUsed(any(UserToken.class));
    }

    @Test
    @DisplayName("Should reject reset with already used token")
    void shouldRejectResetWithAlreadyUsedToken() {
        when(userTokenService.validateToken("used-token", TokenType.PASSWORD_RESET))
                .thenThrow(new AlreadyUsedTokenException());

        assertThatThrownBy(() -> passwordResetService.resetPassword("used-token", "new-password456"))
                .isInstanceOf(AlreadyUsedTokenException.class);

        verify(userRepository, never()).save(any(User.class));
        verify(userTokenService, never()).markUsed(any(UserToken.class));
    }
}
