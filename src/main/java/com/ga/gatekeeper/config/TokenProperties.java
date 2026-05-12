package com.ga.gatekeeper.config;

import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.token")
public class TokenProperties {

    @Positive
    private long emailVerificationTtlMinutes = 1440L;

    @Positive
    private long passwordResetTtlMinutes = 60L;

    public long getEmailVerificationTtlMinutes() {
        return emailVerificationTtlMinutes;
    }

    public void setEmailVerificationTtlMinutes(long emailVerificationTtlMinutes) {
        this.emailVerificationTtlMinutes = emailVerificationTtlMinutes;
    }

    public long getPasswordResetTtlMinutes() {
        return passwordResetTtlMinutes;
    }

    public void setPasswordResetTtlMinutes(long passwordResetTtlMinutes) {
        this.passwordResetTtlMinutes = passwordResetTtlMinutes;
    }

    public Duration emailVerificationTtl() {
        return Duration.ofMinutes(emailVerificationTtlMinutes);
    }

    public Duration passwordResetTtl() {
        return Duration.ofMinutes(passwordResetTtlMinutes);
    }
}
