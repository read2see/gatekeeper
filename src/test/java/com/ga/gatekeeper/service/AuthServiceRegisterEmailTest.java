package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.AuthMapper;
import com.ga.gatekeeper.dto.request.auth.RegisterRequest;
import com.ga.gatekeeper.dto.response.auth.RegisterResponse;
import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserToken;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceRegisterEmailTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthMapper authMapper;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtUtils jwtUtils;

    @Mock
    private UserTokenService userTokenService;

    @Mock
    private OrganizationInviteTokenService organizationInviteTokenService;

    @Mock
    private OrganizationInviteService organizationInviteService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private EmailService emailService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository,
                passwordEncoder,
                authMapper,
                authenticationManager,
                jwtUtils,
                userTokenService,
                organizationInviteTokenService,
                organizationInviteService,
                eventPublisher,
                emailService
        );
    }

    @Test
    @DisplayName("Should issue verification token and publish send email event on register")
    void shouldIssueTokenAndPublishSendEmailEventOnRegister() {
        RegisterRequest request = new RegisterRequest("user@example.com", "password123", "Test User", null);
        UUID userId = UUID.randomUUID();

        User mappedUser = new User();
        mappedUser.setEmail("user@example.com");
        mappedUser.setFullName("Test User");
        mappedUser.setPassword("hashed-password");
        mappedUser.setActive(true);
        mappedUser.setEmailVerified(false);

        UserToken persistedToken = new UserToken();
        EmailMessage emailMessage = new EmailMessage(
                "user@example.com",
                "Verify your Gatekeeper account",
                "mail/email-verification",
                Map.of("name", "Test User", "verificationLink", "http://localhost:8085/api/auth/verify-email?token=raw-token")
        );

        when(userRepository.existsByEmail("user@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(authMapper.toUser(request, "hashed-password")).thenReturn(mappedUser);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(userId);
            return user;
        });
        when(userTokenService.issueToken(any(User.class), eq(TokenType.EMAIL_VERIFICATION)))
                .thenReturn(new UserTokenService.IssuedToken("raw-token", persistedToken));
        when(emailService.forTokenEmail(
                "user@example.com",
                "Test User",
                TokenType.EMAIL_VERIFICATION,
                "raw-token"
        )).thenReturn(emailMessage);
        when(authMapper.toRegisterResponse(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            return new RegisterResponse(saved.getId(), saved.getEmail(), saved.getFullName());
        });

        RegisterResponse response = authService.register(request);

        assertThat(response.id()).isEqualTo(userId);
        assertThat(response.email()).isEqualTo("user@example.com");
        assertThat(response.fullName()).isEqualTo("Test User");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userTokenService).issueToken(userCaptor.capture(), eq(TokenType.EMAIL_VERIFICATION));
        assertThat(userCaptor.getValue().getId()).isEqualTo(userId);

        ArgumentCaptor<SendEmailEvent> eventCaptor = ArgumentCaptor.forClass(SendEmailEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().message()).isEqualTo(emailMessage);
    }
}
