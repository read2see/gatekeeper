package com.ga.gatekeeper.service;

import com.ga.gatekeeper.config.MailProperties;
import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.model.TokenType;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Map;

@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final MailProperties mailProperties;

    public EmailService(
            JavaMailSender mailSender,
            TemplateEngine templateEngine,
            MailProperties mailProperties
    ) {
        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.mailProperties = mailProperties;
    }

    public void send(EmailMessage message) {
        Context context = new Context();
        context.setVariables(message.variables());

        String htmlBody = templateEngine.process(message.templateName(), context);

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            helper.setFrom(mailProperties.getFrom());
            helper.setTo(message.to());
            helper.setSubject(message.subject());
            helper.setText(htmlBody, true);
            mailSender.send(mimeMessage);
        } catch (MessagingException exception) {
            throw new MailSendException("Failed to send email to " + message.to(), exception);
        }
    }

    public EmailMessage forOrganizationInvite(
            String to,
            String organizationName,
            String inviterName,
            String rawToken
    ) {
        String inviteLink = mailProperties.getFrontendBaseUrl() + "/auth/register?invite=" + rawToken;
        Map<String, Object> variables = Map.of(
                "organizationName", organizationName,
                "inviterName", inviterName,
                "inviteLink", inviteLink
        );
        return new EmailMessage(
                to,
                "You've been invited to join " + organizationName + " on Gatekeeper",
                "mail/organization-invite",
                variables
        );
    }

    public EmailMessage forTokenEmail(String to, String name, TokenType type, String rawToken) {
        return switch (type) {
            case EMAIL_VERIFICATION -> buildTokenEmail(
                    to,
                    name,
                    "mail/email-verification",
                    "Verify your Gatekeeper account",
                    mailProperties.getBaseUrl(),
                    "/api/auth/verify-email?token=" + rawToken,
                    "verificationLink"
            );
            case PASSWORD_RESET -> buildTokenEmail(
                    to,
                    name,
                    "mail/password-reset",
                    "Reset your Gatekeeper password",
                    mailProperties.getFrontendBaseUrl(),
                    "/auth/reset-password?token=" + rawToken,
                    "resetLink"
            );
        };
    }

    private EmailMessage buildTokenEmail(
            String to,
            String name,
            String templateName,
            String subject,
            String baseUrl,
            String path,
            String linkVariableName
    ) {
        String link = baseUrl + path;
        Map<String, Object> variables = Map.of(
                "name", name,
                linkVariableName, link
        );
        return new EmailMessage(to, subject, templateName, variables);
    }
}
