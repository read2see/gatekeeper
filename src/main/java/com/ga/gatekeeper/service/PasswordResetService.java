package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.response.auth.ResetPasswordResponse;
import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserToken;
import com.ga.gatekeeper.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetService {

    private final UserRepository userRepository;
    private final UserTokenService userTokenService;
    private final EmailService emailService;
    private final ApplicationEventPublisher eventPublisher;
    private final PasswordEncoder passwordEncoder;

    public PasswordResetService(
            UserRepository userRepository,
            UserTokenService userTokenService,
            EmailService emailService,
            ApplicationEventPublisher eventPublisher,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.userTokenService = userTokenService;
        this.emailService = emailService;
        this.eventPublisher = eventPublisher;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void requestReset(String email) {
        userRepository.findByEmail(email)
                .filter(User::isActive)
                .ifPresent(this::sendResetEmail);
    }

    @Transactional
    public ResetPasswordResponse resetPassword(String rawToken, String newPassword) {
        UserToken userToken = userTokenService.validateToken(rawToken, TokenType.PASSWORD_RESET);

        User user = userToken.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        userTokenService.markUsed(userToken);

        return new ResetPasswordResponse("Your password has been reset. You can now log in.");
    }

    private void sendResetEmail(User user) {
        UserTokenService.IssuedToken issuedToken =
                userTokenService.issueToken(user, TokenType.PASSWORD_RESET);

        EmailMessage emailMessage = emailService.forTokenEmail(
                user.getEmail(),
                user.getFullName(),
                TokenType.PASSWORD_RESET,
                issuedToken.rawToken()
        );
        eventPublisher.publishEvent(new SendEmailEvent(emailMessage));
    }
}
