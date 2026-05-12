package com.ga.gatekeeper.service;

import com.ga.gatekeeper.config.TokenProperties;
import com.ga.gatekeeper.exception.AlreadyUsedTokenException;
import com.ga.gatekeeper.exception.ExpiredTokenException;
import com.ga.gatekeeper.exception.InvalidTokenException;
import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserToken;
import com.ga.gatekeeper.repository.UserTokenRepository;
import com.ga.gatekeeper.util.TokenGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserTokenServiceTest {

    @Mock
    private UserTokenRepository userTokenRepository;

    private TokenProperties tokenProperties;
    private UserTokenService userTokenService;
    private User user;

    @BeforeEach
    void setUp() {
        tokenProperties = new TokenProperties();
        tokenProperties.setEmailVerificationTtlMinutes(1440L);
        tokenProperties.setPasswordResetTtlMinutes(60L);
        userTokenService = new UserTokenService(userTokenRepository, tokenProperties);

        user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("user@example.com");
    }

    @Test
    @DisplayName("Should issue token, delete existing, persist hash not raw, and return raw once")
    void shouldIssueToken() {
        when(userTokenRepository.save(any(UserToken.class))).thenAnswer(invocation -> {
            UserToken saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        UserTokenService.IssuedToken issued = userTokenService.issueToken(
                user,
                TokenType.EMAIL_VERIFICATION,
                Duration.ofMinutes(60)
        );

        verify(userTokenRepository).deleteByUserAndType(user, TokenType.EMAIL_VERIFICATION);

        ArgumentCaptor<UserToken> tokenCaptor = ArgumentCaptor.forClass(UserToken.class);
        verify(userTokenRepository).save(tokenCaptor.capture());

        UserToken saved = tokenCaptor.getValue();
        assertThat(saved.getTokenHash()).isNotEqualTo(issued.rawToken());
        assertThat(saved.getTokenHash()).isEqualTo(TokenGenerator.hash(issued.rawToken()));
        assertThat(saved.getUser()).isEqualTo(user);
        assertThat(saved.getType()).isEqualTo(TokenType.EMAIL_VERIFICATION);
        assertThat(issued.rawToken()).isNotBlank();
        assertThat(issued.persisted()).isSameAs(saved);
    }

    @Test
    @DisplayName("Should replace previous token when issuing again for same user and type")
    void shouldReplacePreviousTokenOnSecondIssue() {
        when(userTokenRepository.save(any(UserToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userTokenService.issueToken(user, TokenType.PASSWORD_RESET, Duration.ofMinutes(30));
        userTokenService.issueToken(user, TokenType.PASSWORD_RESET, Duration.ofMinutes(30));

        verify(userTokenRepository, times(2)).deleteByUserAndType(user, TokenType.PASSWORD_RESET);
        verify(userTokenRepository, times(2)).save(any(UserToken.class));
    }

    @Test
    @DisplayName("Should validate a known raw token and return persisted entity")
    void shouldValidateKnownRawToken() {
        String rawToken = "known-raw-token";
        String tokenHash = TokenGenerator.hash(rawToken);
        UserToken persisted = buildToken(tokenHash, TokenType.EMAIL_VERIFICATION, LocalDateTime.now().plusHours(1), null);

        when(userTokenRepository.findByTokenHashAndType(tokenHash, TokenType.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(persisted));

        UserToken result = userTokenService.validateToken(rawToken, TokenType.EMAIL_VERIFICATION);

        assertThat(result).isSameAs(persisted);
    }

    @Test
    @DisplayName("Should reject unknown raw token")
    void shouldRejectUnknownRawToken() {
        when(userTokenRepository.findByTokenHashAndType(any(), eq(TokenType.PASSWORD_RESET)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> userTokenService.validateToken("unknown-token", TokenType.PASSWORD_RESET))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    @DisplayName("Should reject expired token")
    void shouldRejectExpiredToken() {
        String rawToken = "expired-raw-token";
        String tokenHash = TokenGenerator.hash(rawToken);
        UserToken expired = buildToken(
                tokenHash,
                TokenType.EMAIL_VERIFICATION,
                LocalDateTime.now().minusMinutes(1),
                null
        );

        when(userTokenRepository.findByTokenHashAndType(tokenHash, TokenType.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> userTokenService.validateToken(rawToken, TokenType.EMAIL_VERIFICATION))
                .isInstanceOf(ExpiredTokenException.class);
    }

    @Test
    @DisplayName("Should reject already used token")
    void shouldRejectAlreadyUsedToken() {
        String rawToken = "used-raw-token";
        String tokenHash = TokenGenerator.hash(rawToken);
        UserToken used = buildToken(
                tokenHash,
                TokenType.PASSWORD_RESET,
                LocalDateTime.now().plusHours(1),
                LocalDateTime.now().minusMinutes(5)
        );

        when(userTokenRepository.findByTokenHashAndType(tokenHash, TokenType.PASSWORD_RESET))
                .thenReturn(Optional.of(used));

        assertThatThrownBy(() -> userTokenService.validateToken(rawToken, TokenType.PASSWORD_RESET))
                .isInstanceOf(AlreadyUsedTokenException.class);
    }

    @Test
    @DisplayName("Should mark token as used and persist")
    void shouldMarkTokenAsUsed() {
        UserToken userToken = buildToken(
                "hash-value",
                TokenType.EMAIL_VERIFICATION,
                LocalDateTime.now().plusHours(1),
                null
        );

        userTokenService.markUsed(userToken);

        assertThat(userToken.getUsedAt()).isNotNull();
        verify(userTokenRepository).save(userToken);
    }

    @Test
    @DisplayName("Should set email verification expiry from configured TTL")
    void shouldSetEmailVerificationExpiryFromConfiguredTtl() {
        when(userTokenRepository.save(any(UserToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        LocalDateTime beforeIssue = LocalDateTime.now();
        userTokenService.issueToken(user, TokenType.EMAIL_VERIFICATION);

        ArgumentCaptor<UserToken> tokenCaptor = ArgumentCaptor.forClass(UserToken.class);
        verify(userTokenRepository).save(tokenCaptor.capture());

        LocalDateTime expiresAt = tokenCaptor.getValue().getExpiresAt();
        assertThat(expiresAt)
                .isAfter(beforeIssue.plusMinutes(1439))
                .isBefore(beforeIssue.plusMinutes(1441));
    }

    private UserToken buildToken(
            String tokenHash,
            TokenType type,
            LocalDateTime expiresAt,
            LocalDateTime usedAt
    ) {
        UserToken userToken = new UserToken();
        userToken.setId(UUID.randomUUID());
        userToken.setUser(user);
        userToken.setTokenHash(tokenHash);
        userToken.setType(type);
        userToken.setExpiresAt(expiresAt);
        userToken.setUsedAt(usedAt);
        return userToken;
    }
}
