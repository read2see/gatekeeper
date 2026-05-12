package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserTokenRepository extends JpaRepository<UserToken, UUID> {

    Optional<UserToken> findByTokenHashAndType(String tokenHash, TokenType type);

    Optional<UserToken> findFirstByUserAndTypeOrderByCreatedAtDesc(User user, TokenType type);

    void deleteByUserAndType(User user, TokenType type);
}
