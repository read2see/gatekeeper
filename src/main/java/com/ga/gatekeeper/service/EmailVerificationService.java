package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.response.auth.VerifyEmailResponse;
import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserToken;
import com.ga.gatekeeper.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
public class EmailVerificationService {

    private final UserRepository userRepository;
    private final UserTokenService userTokenService;
    private final EmailService emailService;
    private final ApplicationEventPublisher eventPublisher;

    public EmailVerificationService(
            UserRepository userRepository,
            UserTokenService userTokenService,
            EmailService emailService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.userRepository = userRepository;
        this.userTokenService = userTokenService;
        this.emailService = emailService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public VerifyEmailResponse verifyEmail(String rawToken) {
        UserToken userToken = userTokenService.validateToken(rawToken, TokenType.EMAIL_VERIFICATION);

        User user = userToken.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);

        userTokenService.markUsed(userToken);

        return new VerifyEmailResponse("Your email has been verified. You can now log in.");
    }

    @Transactional
    public void resendVerification(String email) {
        userRepository.findByEmail(email)
                .filter(user -> !user.isEmailVerified())
                .ifPresent(this::sendVerificationEmail);
    }

    private void sendVerificationEmail(User user) {
        UserTokenService.IssuedToken issuedToken =
                userTokenService.issueToken(user, TokenType.EMAIL_VERIFICATION);

        EmailMessage emailMessage = emailService.forTokenEmail(
                user.getEmail(),
                user.getFullName(),
                TokenType.EMAIL_VERIFICATION,
                issuedToken.rawToken()
        );
        eventPublisher.publishEvent(new SendEmailEvent(emailMessage));
    }
}
