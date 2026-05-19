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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganizationInviteTokenServiceTest {

    @Mock
    private OrganizationInviteRepository organizationInviteRepository;

    private TokenProperties tokenProperties;
    private OrganizationInviteTokenService organizationInviteTokenService;

    @BeforeEach
    void setUp() {
        tokenProperties = new TokenProperties();
        tokenProperties.setOrgInviteTtlMinutes(10080L);
        organizationInviteTokenService = new OrganizationInviteTokenService(
                organizationInviteRepository,
                tokenProperties
        );
    }

    @Test
    @DisplayName("Should issue token, persist hash not raw, and return raw once")
    void shouldIssueToken() {
        OrganizationInvite invite = new OrganizationInvite();
        invite.setEmail("new@example.com");
        invite.setStatus(OrganizationInviteStatus.PENDING);

        when(organizationInviteRepository.save(any(OrganizationInvite.class))).thenAnswer(invocation -> {
            OrganizationInvite saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        OrganizationInviteTokenService.IssuedInviteToken issued =
                organizationInviteTokenService.issueToken(invite);

        ArgumentCaptor<OrganizationInvite> inviteCaptor = ArgumentCaptor.forClass(OrganizationInvite.class);
        verify(organizationInviteRepository).save(inviteCaptor.capture());

        OrganizationInvite saved = inviteCaptor.getValue();
        assertThat(saved.getTokenHash()).isNotEqualTo(issued.rawToken());
        assertThat(saved.getTokenHash()).isEqualTo(TokenGenerator.hash(issued.rawToken()));
        assertThat(saved.getExpiresAt()).isAfter(LocalDateTime.now().plusDays(6));
        assertThat(issued.rawToken()).isNotBlank();
        assertThat(issued.persisted()).isSameAs(saved);
    }

    @Test
    @DisplayName("Should validate a known raw token and return persisted entity")
    void shouldValidateKnownRawToken() {
        String rawToken = "known-raw-token";
        String tokenHash = TokenGenerator.hash(rawToken);
        OrganizationInvite persisted = buildInvite(tokenHash, LocalDateTime.now().plusDays(1));

        when(organizationInviteRepository.findByTokenHashAndStatus(tokenHash, OrganizationInviteStatus.PENDING))
                .thenReturn(Optional.of(persisted));

        OrganizationInvite result = organizationInviteTokenService.validateToken(rawToken);

        assertThat(result).isSameAs(persisted);
    }

    @Test
    @DisplayName("Should reject unknown raw token")
    void shouldRejectUnknownRawToken() {
        when(organizationInviteRepository.findByTokenHashAndStatus(any(), eq(OrganizationInviteStatus.PENDING)))
                .thenReturn(Optional.empty());
        when(organizationInviteRepository.findByTokenHashAndStatus(any(), eq(OrganizationInviteStatus.ACCEPTED)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> organizationInviteTokenService.validateToken("unknown-token"))
                .isInstanceOf(InvalidTokenException.class);
    }

    @Test
    @DisplayName("Should reject already accepted token")
    void shouldRejectAlreadyAcceptedToken() {
        String rawToken = "accepted-raw-token";
        String tokenHash = TokenGenerator.hash(rawToken);

        when(organizationInviteRepository.findByTokenHashAndStatus(tokenHash, OrganizationInviteStatus.PENDING))
                .thenReturn(Optional.empty());
        when(organizationInviteRepository.findByTokenHashAndStatus(tokenHash, OrganizationInviteStatus.ACCEPTED))
                .thenReturn(Optional.of(buildInvite(tokenHash, LocalDateTime.now().plusDays(1))));

        assertThatThrownBy(() -> organizationInviteTokenService.validateToken(rawToken))
                .isInstanceOf(AlreadyUsedTokenException.class);
    }

    @Test
    @DisplayName("Should reject expired token")
    void shouldRejectExpiredToken() {
        String rawToken = "expired-raw-token";
        String tokenHash = TokenGenerator.hash(rawToken);
        OrganizationInvite expired = buildInvite(tokenHash, LocalDateTime.now().minusMinutes(1));

        when(organizationInviteRepository.findByTokenHashAndStatus(tokenHash, OrganizationInviteStatus.PENDING))
                .thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> organizationInviteTokenService.validateToken(rawToken))
                .isInstanceOf(ExpiredTokenException.class);
    }

    @Test
    @DisplayName("Should mark invite as accepted and persist")
    void shouldMarkInviteAsAccepted() {
        OrganizationInvite invite = buildInvite("hash-value", LocalDateTime.now().plusDays(1));
        User user = new User();
        user.setId(UUID.randomUUID());

        organizationInviteTokenService.markAccepted(invite, user);

        assertThat(invite.getStatus()).isEqualTo(OrganizationInviteStatus.ACCEPTED);
        assertThat(invite.getAcceptedAt()).isNotNull();
        assertThat(invite.getAcceptedByUser()).isEqualTo(user);
        verify(organizationInviteRepository).save(invite);
    }

    @Test
    @DisplayName("Should revoke pending invite for organization and email")
    void shouldRevokePendingInvite() {
        UUID organizationId = UUID.randomUUID();
        String email = "new@example.com";
        OrganizationInvite pending = buildInvite("hash-value", LocalDateTime.now().plusDays(1));

        when(organizationInviteRepository.findByOrganizationIdAndEmailAndStatus(
                organizationId,
                email,
                OrganizationInviteStatus.PENDING
        )).thenReturn(Optional.of(pending));

        organizationInviteTokenService.revokePendingInvite(organizationId, email);

        assertThat(pending.getStatus()).isEqualTo(OrganizationInviteStatus.REVOKED);
        verify(organizationInviteRepository).save(pending);
    }

    private OrganizationInvite buildInvite(String tokenHash, LocalDateTime expiresAt) {
        OrganizationInvite invite = new OrganizationInvite();
        invite.setId(UUID.randomUUID());
        invite.setTokenHash(tokenHash);
        invite.setStatus(OrganizationInviteStatus.PENDING);
        invite.setExpiresAt(expiresAt);
        return invite;
    }
}
