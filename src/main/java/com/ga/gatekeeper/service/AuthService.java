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
import com.ga.gatekeeper.model.OrganizationInvite;
import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.security.GatekeeperUserDetails;
import com.ga.gatekeeper.security.JwtUtils;
import jakarta.transaction.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthMapper authMapper;
    private final AuthenticationManager authenticationManager;
    private final JwtUtils jwtUtils;
    private final UserTokenService userTokenService;
    private final OrganizationInviteTokenService organizationInviteTokenService;
    private final OrganizationInviteService organizationInviteService;
    private final ApplicationEventPublisher eventPublisher;
    private final EmailService emailService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthMapper authMapper,
            AuthenticationManager authenticationManager,
            JwtUtils jwtUtils,
            UserTokenService userTokenService,
            OrganizationInviteTokenService organizationInviteTokenService,
            OrganizationInviteService organizationInviteService,
            ApplicationEventPublisher eventPublisher,
            EmailService emailService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authMapper = authMapper;
        this.authenticationManager = authenticationManager;
        this.jwtUtils = jwtUtils;
        this.userTokenService = userTokenService;
        this.organizationInviteTokenService = organizationInviteTokenService;
        this.organizationInviteService = organizationInviteService;
        this.eventPublisher = eventPublisher;
        this.emailService = emailService;
    }

    @Transactional
    public LoginResult login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );

        GatekeeperUserDetails userDetails = (GatekeeperUserDetails) authentication.getPrincipal();
        User user = userDetails.getUser();

        if (!user.isEmailVerified()) {
            throw new EmailNotVerifiedException();
        }

        List<String> platformRoleCodes = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .toList();

        String token = jwtUtils.generateToken(user.getId(), user.getEmail(), platformRoleCodes);
        ResponseCookie cookie = jwtUtils.buildAuthCookie(token);
        LoginResponse response = authMapper.toLoginResponse(user);
        return new LoginResult(response, cookie);
    }

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (hasInviteToken(request)) {
            return registerWithInvite(request);
        }
        return registerWithoutInvite(request);
    }

    private RegisterResponse registerWithoutInvite(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateEmailException("Email already exists.");
        }

        User user = authMapper.toUser(request, passwordEncoder.encode(request.password()));
        User saved = userRepository.save(user);

        UserTokenService.IssuedToken issuedToken =
                userTokenService.issueToken(saved, TokenType.EMAIL_VERIFICATION);

        EmailMessage emailMessage = emailService.forTokenEmail(
                saved.getEmail(),
                saved.getFullName(),
                TokenType.EMAIL_VERIFICATION,
                issuedToken.rawToken()
        );
        eventPublisher.publishEvent(new SendEmailEvent(emailMessage));

        return authMapper.toRegisterResponse(saved);
    }

    private RegisterResponse registerWithInvite(RegisterRequest request) {
        OrganizationInvite invite = organizationInviteTokenService.validateToken(request.inviteToken());

        if (!invite.getEmail().equalsIgnoreCase(request.email().trim())) {
            throw new InviteEmailMismatchException();
        }

        if (userRepository.existsByEmail(invite.getEmail())) {
            throw new DuplicateEmailException("Email already exists.");
        }

        User user = authMapper.toUser(request, passwordEncoder.encode(request.password()));
        user.setEmail(invite.getEmail());
        user.setEmailVerified(true);
        User saved = userRepository.save(user);

        organizationInviteService.acceptInvite(invite, saved);

        return authMapper.toRegisterResponse(saved);
    }

    private static boolean hasInviteToken(RegisterRequest request) {
        return request.inviteToken() != null && !request.inviteToken().isBlank();
    }

    public ResponseCookie logout() {
        return jwtUtils.clearAuthCookie();
    }

    @Transactional
    public ChangePasswordResponse changePassword(ChangePasswordRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        }

        String email = resolveAuthenticatedEmail(authentication);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new IncorrectPasswordException();
        }

        if (request.currentPassword().equals(request.newPassword())) {
            throw new SamePasswordException();
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        userTokenService.invalidateActiveTokens(user, TokenType.PASSWORD_RESET);

        return new ChangePasswordResponse("Your password has been changed.");
    }

    @Transactional
    public MeResponse me() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
        }

        String email = resolveAuthenticatedEmail(authentication);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        List<String> platformRoleCodes = extractPlatformRoleCodes(authentication);
        return authMapper.toMeResponse(user, platformRoleCodes);
    }

    private static String resolveAuthenticatedEmail(Authentication authentication) {
        Object principal = authentication.getPrincipal();
        if (principal instanceof GatekeeperUserDetails userDetails) {
            return userDetails.getUsername();
        }
        if (principal instanceof String email && !"anonymousUser".equals(email)) {
            return email;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
    }

    private static List<String> extractPlatformRoleCodes(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .map(authority -> authority.substring("ROLE_".length()))
                .toList();
    }

    public record LoginResult(LoginResponse response, ResponseCookie cookie) {
    }
}
