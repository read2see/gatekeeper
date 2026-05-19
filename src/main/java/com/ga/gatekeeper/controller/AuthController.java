package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.config.MailProperties;
import com.ga.gatekeeper.dto.request.auth.ChangePasswordRequest;
import com.ga.gatekeeper.dto.request.auth.ForgotPasswordRequest;
import com.ga.gatekeeper.dto.request.auth.LoginRequest;
import com.ga.gatekeeper.dto.request.auth.RegisterRequest;
import com.ga.gatekeeper.dto.request.auth.ResendVerificationRequest;
import com.ga.gatekeeper.dto.request.auth.ResetPasswordRequest;
import com.ga.gatekeeper.dto.response.auth.ChangePasswordResponse;
import com.ga.gatekeeper.dto.response.auth.LoginResponse;
import com.ga.gatekeeper.dto.response.auth.MeResponse;
import com.ga.gatekeeper.dto.response.auth.RegisterResponse;
import com.ga.gatekeeper.dto.response.auth.ResetPasswordResponse;
import com.ga.gatekeeper.dto.response.invite.InviteRegistrationResponse;
import com.ga.gatekeeper.service.AuthService;
import com.ga.gatekeeper.service.EmailVerificationService;
import com.ga.gatekeeper.service.OrganizationInviteService;
import com.ga.gatekeeper.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/auth")
public class AuthController {

    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;
    private final OrganizationInviteService organizationInviteService;
    private final PasswordResetService passwordResetService;
    private final MailProperties mailProperties;

    public AuthController(
            AuthService authService,
            EmailVerificationService emailVerificationService,
            OrganizationInviteService organizationInviteService,
            PasswordResetService passwordResetService,
            MailProperties mailProperties
    ) {
        this.authService = authService;
        this.emailVerificationService = emailVerificationService;
        this.organizationInviteService = organizationInviteService;
        this.passwordResetService = passwordResetService;
        this.mailProperties = mailProperties;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest registerRequest) {
        return authService.register(registerRequest);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest loginRequest) {
        AuthService.LoginResult result = authService.login(loginRequest);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, result.cookie().toString())
                .body(result.response());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, authService.logout().toString())
                .build();
    }

    @GetMapping("/me")
    public MeResponse me() {
        return authService.me();
    }

    @GetMapping("/invite")
    public InviteRegistrationResponse validateInvite(@RequestParam("token") String token) {
        OrganizationInviteService.InviteRegistrationDetails details =
                organizationInviteService.validateForRegistration(token);

        return new InviteRegistrationResponse(
                details.email(),
                details.organizationName(),
                details.roleCode(),
                details.expiresAt()
        );
    }

    @GetMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(@RequestParam("token") String token) {
        emailVerificationService.verifyEmail(token);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(UriComponentsBuilder.fromUriString(mailProperties.getFrontendBaseUrl())
                        .path("/auth/login")
                        .queryParam("verified", "1")
                        .build()
                        .toUri())
                .build();
    }

    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        emailVerificationService.resendVerification(request.email());
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.email());
    }

    @PostMapping("/reset-password")
    public ResetPasswordResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return passwordResetService.resetPassword(request.token(), request.password());
    }

    @PostMapping("/change-password")
    public ChangePasswordResponse changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return authService.changePassword(request);
    }
}
