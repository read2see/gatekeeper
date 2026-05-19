package com.ga.gatekeeper.service;

import com.ga.gatekeeper.config.MailProperties;
import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.model.TokenType;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    private static final String FROM_ADDRESS = "no-reply@gatekeeper.local";
    private static final String BASE_URL = "http://localhost:8085";
    private static final String FRONTEND_BASE_URL = "http://localhost:3000";

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private TemplateEngine templateEngine;

    private MailProperties mailProperties;
    private EmailService emailService;

    @BeforeEach
    void setUp() {
        mailProperties = new MailProperties();
        mailProperties.setFrom(FROM_ADDRESS);
        mailProperties.setBaseUrl(BASE_URL);
        mailProperties.setFrontendBaseUrl(FRONTEND_BASE_URL);
        emailService = new EmailService(mailSender, templateEngine, mailProperties);
    }

    @Test
    @DisplayName("Should send MIME message with configured from, recipient, and subject")
    void shouldSendMimeMessageWithRecipientAndSubject() throws Exception {
        EmailMessage message = new EmailMessage(
                "user@example.com",
                "Verify your Gatekeeper account",
                "mail/email-verification",
                Map.of("name", "Alex", "verificationLink", BASE_URL + "/api/auth/verify-email?token=abc")
        );
        String renderedHtml = "<html><body>Hi Alex</body></html>";

        JavaMailSenderImpl realSender = new JavaMailSenderImpl();
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> realSender.createMimeMessage());
        when(templateEngine.process(eq("mail/email-verification"), any())).thenReturn(renderedHtml);

        emailService.send(message);

        verify(templateEngine).process(eq("mail/email-verification"), any());

        ArgumentCaptor<MimeMessage> mimeCaptor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(mimeCaptor.capture());

        MimeMessage sent = mimeCaptor.getValue();
        assertThat(sent.getFrom()[0].toString()).isEqualTo(FROM_ADDRESS);
        assertThat(sent.getAllRecipients()[0].toString()).isEqualTo("user@example.com");
        assertThat(sent.getSubject()).isEqualTo("Verify your Gatekeeper account");
        assertThat(htmlBodyOf(sent)).isEqualTo(renderedHtml);
    }

    @Test
    @DisplayName("Should render email verification template with name and verification link")
    void shouldRenderEmailVerificationTemplate() throws Exception {
        MailProperties properties = new MailProperties();
        properties.setFrom(FROM_ADDRESS);
        properties.setBaseUrl(BASE_URL);

        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        JavaMailSenderImpl realSender = new JavaMailSenderImpl();
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> realSender.createMimeMessage());

        EmailService renderingService = new EmailService(mailSender, engine, properties);
        EmailMessage message = renderingService.forTokenEmail(
                "user@example.com",
                "Alex",
                TokenType.EMAIL_VERIFICATION,
                "raw-token-123"
        );

        renderingService.send(message);

        ArgumentCaptor<MimeMessage> mimeCaptor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(mimeCaptor.capture());

        String htmlBody = htmlBodyOf(mimeCaptor.getValue());
        assertThat(htmlBody).contains("Alex");
        assertThat(htmlBody).contains(BASE_URL + "/api/auth/verify-email?token=raw-token-123");
    }

    @Test
    @DisplayName("Should build email verification message with verification link")
    void shouldBuildEmailVerificationMessage() {
        EmailMessage message = emailService.forTokenEmail(
                "user@example.com",
                "Alex",
                TokenType.EMAIL_VERIFICATION,
                "raw-token-123"
        );

        assertThat(message.to()).isEqualTo("user@example.com");
        assertThat(message.subject()).isEqualTo("Verify your Gatekeeper account");
        assertThat(message.templateName()).isEqualTo("mail/email-verification");
        assertThat(message.variables())
                .containsEntry("name", "Alex")
                .containsEntry("verificationLink", BASE_URL + "/api/auth/verify-email?token=raw-token-123");
    }

    @Test
    @DisplayName("Should build password reset message with reset link")
    void shouldBuildPasswordResetMessage() {
        EmailMessage message = emailService.forTokenEmail(
                "user@example.com",
                "Alex",
                TokenType.PASSWORD_RESET,
                "reset-token-456"
        );

        assertThat(message.to()).isEqualTo("user@example.com");
        assertThat(message.subject()).isEqualTo("Reset your Gatekeeper password");
        assertThat(message.templateName()).isEqualTo("mail/password-reset");
        assertThat(message.variables())
                .containsEntry("name", "Alex")
                .containsEntry("resetLink", FRONTEND_BASE_URL + "/reset-password?token=reset-token-456");
    }

    @Test
    @DisplayName("Should build organization invite message with invite link")
    void shouldBuildOrganizationInviteMessage() {
        EmailMessage message = emailService.forOrganizationInvite(
                "new@example.com",
                "Acme Corp",
                "Owner User",
                "invite-token-789"
        );

        assertThat(message.to()).isEqualTo("new@example.com");
        assertThat(message.subject()).isEqualTo("You've been invited to join Acme Corp on Gatekeeper");
        assertThat(message.templateName()).isEqualTo("mail/organization-invite");
        assertThat(message.variables())
                .containsEntry("organizationName", "Acme Corp")
                .containsEntry("inviterName", "Owner User")
                .containsEntry("inviteLink", FRONTEND_BASE_URL + "/auth/register?invite=invite-token-789");
    }

    @Test
    @DisplayName("Should render organization invite template with org, inviter, and invite link")
    void shouldRenderOrganizationInviteTemplate() throws Exception {
        MailProperties properties = new MailProperties();
        properties.setFrom(FROM_ADDRESS);
        properties.setFrontendBaseUrl(FRONTEND_BASE_URL);

        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        JavaMailSenderImpl realSender = new JavaMailSenderImpl();
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> realSender.createMimeMessage());

        EmailService renderingService = new EmailService(mailSender, engine, properties);
        EmailMessage message = renderingService.forOrganizationInvite(
                "new@example.com",
                "Acme Corp",
                "Owner User",
                "invite-token-789"
        );

        renderingService.send(message);

        ArgumentCaptor<MimeMessage> mimeCaptor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(mimeCaptor.capture());

        String htmlBody = htmlBodyOf(mimeCaptor.getValue());
        assertThat(htmlBody).contains("Acme Corp");
        assertThat(htmlBody).contains("Owner User");
        assertThat(htmlBody).contains(FRONTEND_BASE_URL + "/auth/register?invite=invite-token-789");
    }

    private static String htmlBodyOf(MimeMessage message) throws Exception {
        return extractTextContent(message.getContent());
    }

    private static String extractTextContent(Object content) throws Exception {
        if (content instanceof String string) {
            return string;
        }
        if (content instanceof MimeMultipart multipart) {
            for (int i = 0; i < multipart.getCount(); i++) {
                String partContent = extractTextContent(multipart.getBodyPart(i).getContent());
                if (!partContent.isBlank()) {
                    return partContent;
                }
            }
        }
        throw new IllegalStateException("Unexpected MIME content: " + content.getClass());
    }
}
