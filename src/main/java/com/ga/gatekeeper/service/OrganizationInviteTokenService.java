package com.ga.gatekeeper.service;

import com.ga.gatekeeper.config.TokenProperties;
import com.ga.gatekeeper.exception.AlreadyUsedTokenException;
import com.ga.gatekeeper.exception.ExpiredTokenException;
import com.ga.gatekeeper.exception.InvalidTokenException;
import com.ga.gatekeeper.model.OrganizationInvite;
import com.ga.gatekeeper.model.OrganizationInviteStatus;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.OrganizationInviteRepository;
import com.ga.gatekeeper.util.TokenGenerator;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class OrganizationInviteTokenService {

    private final OrganizationInviteRepository organizationInviteRepository;
    private final TokenProperties tokenProperties;

    public OrganizationInviteTokenService(
            OrganizationInviteRepository organizationInviteRepository,
            TokenProperties tokenProperties
    ) {
        this.organizationInviteRepository = organizationInviteRepository;
        this.tokenProperties = tokenProperties;
    }

    public record IssuedInviteToken(String rawToken, OrganizationInvite persisted) {}

    @Transactional
    public IssuedInviteToken issueToken(OrganizationInvite invite) {
        String rawToken = TokenGenerator.generateToken();
        String tokenHash = TokenGenerator.hash(rawToken);

        invite.setTokenHash(tokenHash);
        invite.setExpiresAt(LocalDateTime.now().plus(tokenProperties.orgInviteTtl()));

        OrganizationInvite persisted = organizationInviteRepository.save(invite);
        return new IssuedInviteToken(rawToken, persisted);
    }

    public OrganizationInvite validateToken(String rawToken) {
        String tokenHash = TokenGenerator.hash(rawToken);

        OrganizationInvite invite = organizationInviteRepository
                .findByTokenHashAndStatus(tokenHash, OrganizationInviteStatus.PENDING)
                .orElseThrow(() -> resolveMissingTokenException(tokenHash));

        if (invite.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new ExpiredTokenException();
        }

        return invite;
    }

    @Transactional
    public void markAccepted(OrganizationInvite invite, User acceptedByUser) {
        invite.setStatus(OrganizationInviteStatus.ACCEPTED);
        invite.setAcceptedAt(LocalDateTime.now());
        invite.setAcceptedByUser(acceptedByUser);
        organizationInviteRepository.save(invite);
    }

    @Transactional
    public void revokePendingInvite(UUID organizationId, String email) {
        organizationInviteRepository.findByOrganizationIdAndEmailAndStatus(
                organizationId,
                email,
                OrganizationInviteStatus.PENDING
        ).ifPresent(invite -> {
            invite.setStatus(OrganizationInviteStatus.REVOKED);
            organizationInviteRepository.save(invite);
        });
    }

    private InvalidTokenException resolveMissingTokenException(String tokenHash) {
        if (organizationInviteRepository
                .findByTokenHashAndStatus(tokenHash, OrganizationInviteStatus.ACCEPTED)
                .isPresent()) {
            throw new AlreadyUsedTokenException();
        }
        return new InvalidTokenException();
    }
}
