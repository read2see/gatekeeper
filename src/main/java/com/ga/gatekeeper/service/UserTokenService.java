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
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class UserTokenService {

    private final UserTokenRepository userTokenRepository;
    private final TokenProperties tokenProperties;

    public UserTokenService(UserTokenRepository userTokenRepository, TokenProperties tokenProperties) {
        this.userTokenRepository = userTokenRepository;
        this.tokenProperties = tokenProperties;
    }

    public record IssuedToken(String rawToken, UserToken persisted) {}

    public IssuedToken issueToken(User user, TokenType type) {
        Duration ttl = switch (type) {
            case EMAIL_VERIFICATION -> tokenProperties.emailVerificationTtl();
            case PASSWORD_RESET -> tokenProperties.passwordResetTtl();
        };
        return issueToken(user, type, ttl);
    }

    @Transactional
    public IssuedToken issueToken(User user, TokenType type, Duration ttl) {
        userTokenRepository.deleteByUserAndType(user, type);

        String rawToken = TokenGenerator.generateToken();
        String tokenHash = TokenGenerator.hash(rawToken);

        UserToken userToken = new UserToken();
        userToken.setUser(user);
        userToken.setTokenHash(tokenHash);
        userToken.setType(type);
        userToken.setExpiresAt(LocalDateTime.now().plus(ttl));

        UserToken persisted = userTokenRepository.save(userToken);
        return new IssuedToken(rawToken, persisted);
    }

    public UserToken validateToken(String rawToken, TokenType type) {
        String tokenHash = TokenGenerator.hash(rawToken);
        UserToken userToken = userTokenRepository.findByTokenHashAndType(tokenHash, type)
                .orElseThrow(InvalidTokenException::new);

        if (userToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ExpiredTokenException();
        }

        if (userToken.getUsedAt() != null) {
            throw new AlreadyUsedTokenException();
        }

        return userToken;
    }

    @Transactional
    public void markUsed(UserToken userToken) {
        userToken.setUsedAt(LocalDateTime.now());
        userTokenRepository.save(userToken);
    }

    @Transactional
    public void invalidateActiveTokens(User user, TokenType type) {
        userTokenRepository.deleteByUserAndType(user, type);
    }

    public boolean isExpired(User user, TokenType type) {
        return userTokenRepository.findFirstByUserAndTypeOrderByCreatedAtDesc(user, type)
                .map(token -> token.getExpiresAt().isBefore(LocalDateTime.now()))
                .orElse(true);
    }
}
