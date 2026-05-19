package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.AuthMapper;
import com.ga.gatekeeper.dto.request.auth.ChangePasswordRequest;
import com.ga.gatekeeper.dto.request.auth.LoginRequest;
import com.ga.gatekeeper.dto.request.auth.RegisterRequest;
import com.ga.gatekeeper.dto.response.auth.ChangePasswordResponse;
import com.ga.gatekeeper.dto.response.auth.LoginResponse;
import com.ga.gatekeeper.dto.response.auth.MeResponse;
import com.ga.gatekeeper.dto.response.auth.RegisterResponse;
import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.exception.DuplicateEmailException;
import com.ga.gatekeeper.exception.EmailNotVerifiedException;
import com.ga.gatekeeper.exception.IncorrectPasswordException;
import com.ga.gatekeeper.exception.InviteEmailMismatchException;
import com.ga.gatekeeper.exception.SamePasswordException;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.OrganizationInvite;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserToken;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import com.ga.gatekeeper.security.GatekeeperUserDetails;
import com.ga.gatekeeper.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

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
    @DisplayName("Should register new user with hashed password and defaults and no platform role assignments")
    void shouldRegisterNewUserWithoutPlatformRoles() {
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
        when(authMapper.toRegisterResponse(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            return new RegisterResponse(saved.getId(), saved.getEmail(), saved.getFullName());
        });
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

        RegisterResponse response = authService.register(request);

        assertThat(response.id()).isEqualTo(userId);
        assertThat(response.email()).isEqualTo("user@example.com");
        assertThat(response.fullName()).isEqualTo("Test User");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertThat(savedUser.getPassword()).isEqualTo("hashed-password");
        assertThat(savedUser.isActive()).isTrue();
        assertThat(savedUser.isEmailVerified()).isFalse();
        assertThat(savedUser.getUserPlatformRoles()).isEmpty();
    }

    @Test
    @DisplayName("Should reject duplicate email")
    void shouldRejectDuplicateEmail() {
        RegisterRequest request = new RegisterRequest("exists@example.com", "password123", "Test User", null);
        when(userRepository.existsByEmail("exists@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(DuplicateEmailException.class);

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should register invited user as verified without sending verification email")
    void shouldRegisterInvitedUserAsVerifiedWithoutVerificationEmail() {
        RegisterRequest request = new RegisterRequest(
                "invited@example.com",
                "password123",
                "Invited User",
                "raw-invite-token"
        );
        UUID userId = UUID.randomUUID();

        Organization organization = new Organization();
        organization.setName("Acme Corp");

        Role role = new Role();
        role.setCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        OrganizationInvite invite = new OrganizationInvite();
        invite.setEmail("invited@example.com");
        invite.setOrganization(organization);
        invite.setRole(role);

        User mappedUser = new User();
        mappedUser.setEmail("invited@example.com");
        mappedUser.setFullName("Invited User");
        mappedUser.setPassword("hashed-password");

        when(organizationInviteTokenService.validateToken("raw-invite-token")).thenReturn(invite);
        when(userRepository.existsByEmail("invited@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("hashed-password");
        when(authMapper.toUser(request, "hashed-password")).thenReturn(mappedUser);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(userId);
            return user;
        });
        when(authMapper.toRegisterResponse(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            return new RegisterResponse(saved.getId(), saved.getEmail(), saved.getFullName());
        });

        RegisterResponse response = authService.register(request);

        assertThat(response.id()).isEqualTo(userId);
        assertThat(response.email()).isEqualTo("invited@example.com");

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertThat(savedUser.isEmailVerified()).isTrue();
        assertThat(savedUser.getEmail()).isEqualTo("invited@example.com");

        verify(organizationInviteService).acceptInvite(invite, savedUser);
        verify(userTokenService, never()).issueToken(any(User.class), any(TokenType.class));
        verify(eventPublisher, never()).publishEvent(any(SendEmailEvent.class));
    }

    @Test
    @DisplayName("Should reject invite registration when email does not match invite")
    void shouldRejectInviteRegistrationWhenEmailDoesNotMatch() {
        RegisterRequest request = new RegisterRequest(
                "other@example.com",
                "password123",
                "Other User",
                "raw-invite-token"
        );

        OrganizationInvite invite = new OrganizationInvite();
        invite.setEmail("invited@example.com");

        when(organizationInviteTokenService.validateToken("raw-invite-token")).thenReturn(invite);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(InviteEmailMismatchException.class);

        verify(userRepository, never()).save(any(User.class));
        verify(organizationInviteService, never()).acceptInvite(any(), any());
    }

    @Test
    @DisplayName("Should login verified user and issue JWT cookie with platform role codes")
    void shouldLoginVerifiedUserAndIssueJwtCookie() {
        LoginRequest request = new LoginRequest("user@example.com", "password123");
        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setEmail("user@example.com");
        user.setFullName("Test User");
        user.setPassword("hashed-password");
        user.setActive(true);
        user.setEmailVerified(true);

        GatekeeperUserDetails userDetails = new GatekeeperUserDetails(user, List.of("PLATFORM_ADMIN"));
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );
        ResponseCookie cookie = ResponseCookie.from(JwtUtils.ACCESS_TOKEN_COOKIE_NAME, "jwt-token").build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(jwtUtils.generateToken(userId, "user@example.com", List.of("PLATFORM_ADMIN")))
                .thenReturn("jwt-token");
        when(jwtUtils.buildAuthCookie("jwt-token")).thenReturn(cookie);
        when(authMapper.toLoginResponse(user)).thenReturn(new LoginResponse(userId, "user@example.com", "Test User"));

        AuthService.LoginResult result = authService.login(request);

        assertThat(result.response().id()).isEqualTo(userId);
        assertThat(result.response().email()).isEqualTo("user@example.com");
        assertThat(result.response().fullName()).isEqualTo("Test User");
        assertThat(result.cookie()).isEqualTo(cookie);

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        verify(jwtUtils).generateToken(eq(userId), eq("user@example.com"), eq(List.of("PLATFORM_ADMIN")));
    }

    @Test
    @DisplayName("Should login verified user with no platform roles and issue JWT with empty role list")
    void shouldLoginVerifiedUserWithNoPlatformRoles() {
        LoginRequest request = new LoginRequest("user@example.com", "password123");
        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setEmail("user@example.com");
        user.setFullName("Test User");
        user.setActive(true);
        user.setEmailVerified(true);

        GatekeeperUserDetails userDetails = new GatekeeperUserDetails(user, List.of());
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(jwtUtils.generateToken(userId, "user@example.com", List.of())).thenReturn("jwt-token");
        when(jwtUtils.buildAuthCookie("jwt-token")).thenReturn(
                ResponseCookie.from(JwtUtils.ACCESS_TOKEN_COOKIE_NAME, "jwt-token").build()
        );
        when(authMapper.toLoginResponse(user)).thenReturn(new LoginResponse(userId, "user@example.com", "Test User"));

        authService.login(request);

        verify(jwtUtils).generateToken(userId, "user@example.com", List.of());
    }

    @Test
    @DisplayName("Should reject invalid credentials")
    void shouldRejectInvalidCredentials() {
        LoginRequest request = new LoginRequest("user@example.com", "wrong-password");
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtUtils, never()).generateToken(any(), any(), any());
    }

    @Test
    @DisplayName("Should reject login when email is not verified")
    void shouldRejectLoginWhenEmailNotVerified() {
        LoginRequest request = new LoginRequest("user@example.com", "password123");
        UUID userId = UUID.randomUUID();

        User user = new User();
        user.setId(userId);
        user.setEmail("user@example.com");
        user.setFullName("Test User");
        user.setActive(true);
        user.setEmailVerified(false);

        GatekeeperUserDetails userDetails = new GatekeeperUserDetails(user, List.of());
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);

        assertThatThrownBy(() -> authService.login(request))
                .isInstanceOf(EmailNotVerifiedException.class);

        verify(jwtUtils, never()).generateToken(any(), any(), any());
    }

    @Test
    @DisplayName("Should return current user profile from security context")
    void shouldReturnCurrentUserProfile() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("user@example.com");
        user.setFullName("Test User");
        user.setEmailVerified(true);

        Authentication authentication = new UsernamePasswordAuthenticationToken(
                "user@example.com",
                null,
                List.of()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(authMapper.toMeResponse(user, List.of())).thenReturn(
                new MeResponse(userId, "user@example.com", "Test User", true, List.of())
        );

        try {
            MeResponse response = authService.me();

            assertThat(response.id()).isEqualTo(userId);
            assertThat(response.email()).isEqualTo("user@example.com");
            assertThat(response.fullName()).isEqualTo("Test User");
            assertThat(response.emailVerified()).isTrue();
            assertThat(response.platformRoles()).isEmpty();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("Should return platform roles from security context on me")
    void shouldReturnPlatformRolesFromSecurityContext() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("admin@example.com");
        user.setFullName("Admin User");
        user.setEmailVerified(true);

        GatekeeperUserDetails userDetails = new GatekeeperUserDetails(user, List.of("PLATFORM_ADMIN"));
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(user));
        when(authMapper.toMeResponse(user, List.of("PLATFORM_ADMIN"))).thenReturn(
                new MeResponse(userId, "admin@example.com", "Admin User", true, List.of("PLATFORM_ADMIN"))
        );

        try {
            MeResponse response = authService.me();

            assertThat(response.platformRoles()).containsExactly("PLATFORM_ADMIN");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("Should change password with correct current password")
    void shouldChangePasswordWithCorrectCurrentPassword() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("user@example.com");
        user.setPassword("hashed-old-password");

        GatekeeperUserDetails userDetails = new GatekeeperUserDetails(user, List.of());
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        ChangePasswordRequest request = new ChangePasswordRequest("old-password123", "new-password456");

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old-password123", "hashed-old-password")).thenReturn(true);
        when(passwordEncoder.encode("new-password456")).thenReturn("hashed-new-password");
        when(userRepository.save(user)).thenReturn(user);

        try {
            ChangePasswordResponse response = authService.changePassword(request);

            assertThat(response.message()).isEqualTo("Your password has been changed.");
            assertThat(user.getPassword()).isEqualTo("hashed-new-password");
            verify(userRepository).save(user);
            verify(userTokenService).invalidateActiveTokens(user, TokenType.PASSWORD_RESET);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("Should reject change password with wrong current password")
    void shouldRejectChangePasswordWithWrongCurrentPassword() {
        User user = new User();
        user.setEmail("user@example.com");
        user.setPassword("hashed-old-password");

        GatekeeperUserDetails userDetails = new GatekeeperUserDetails(user, List.of());
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        ChangePasswordRequest request = new ChangePasswordRequest("wrong-password", "new-password456");

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "hashed-old-password")).thenReturn(false);

        try {
            assertThatThrownBy(() -> authService.changePassword(request))
                    .isInstanceOf(IncorrectPasswordException.class);

            verify(userRepository, never()).save(any(User.class));
            verify(userTokenService, never()).invalidateActiveTokens(any(User.class), any(TokenType.class));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("Should reject change password when new password matches current password")
    void shouldRejectChangePasswordWhenNewPasswordMatchesCurrent() {
        User user = new User();
        user.setEmail("user@example.com");
        user.setPassword("hashed-old-password");

        GatekeeperUserDetails userDetails = new GatekeeperUserDetails(user, List.of());
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        ChangePasswordRequest request = new ChangePasswordRequest("same-password", "same-password");

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("same-password", "hashed-old-password")).thenReturn(true);

        try {
            assertThatThrownBy(() -> authService.changePassword(request))
                    .isInstanceOf(SamePasswordException.class);

            verify(passwordEncoder, never()).encode(any());
            verify(userRepository, never()).save(any(User.class));
            verify(userTokenService, never()).invalidateActiveTokens(any(User.class), any(TokenType.class));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("Should reject change password when not authenticated")
    void shouldRejectChangePasswordWhenNotAuthenticated() {
        SecurityContextHolder.clearContext();

        ChangePasswordRequest request = new ChangePasswordRequest("old-password123", "new-password456");

        assertThatThrownBy(() -> authService.changePassword(request))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("Should reject me when not authenticated")
    void shouldRejectMeWhenNotAuthenticated() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(() -> authService.me())
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
