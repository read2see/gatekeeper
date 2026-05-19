package com.ga.gatekeeper.service;

import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.OrganizationInvite;
import com.ga.gatekeeper.model.OrganizationInviteStatus;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrganizationInviteServiceTest {

    @Mock
    private OrgAuthorizationService orgAuthorizationService;

    @Mock
    private MembershipService membershipService;

    @Mock
    private OrganizationInviteTokenService organizationInviteTokenService;

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private RoleAssignmentValidator roleAssignmentValidator;

    @Mock
    private EmailService emailService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private OrganizationInviteService organizationInviteService;

    private UUID organizationId;
    private Organization organization;
    private User invitedBy;
    private Role role;

    @BeforeEach
    void setUp() {
        organizationInviteService = new OrganizationInviteService(
                orgAuthorizationService,
                membershipService,
                organizationInviteTokenService,
                organizationRepository,
                userRepository,
                roleRepository,
                roleAssignmentValidator,
                emailService,
                eventPublisher
        );

        organizationId = UUID.randomUUID();
        organization = new Organization();
        organization.setId(organizationId);
        organization.setName("Acme Corp");

        invitedBy = new User();
        invitedBy.setId(UUID.randomUUID());
        invitedBy.setFullName("Owner User");

        role = new Role();
        role.setCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE);
    }

    @Test
    @DisplayName("Should add existing user directly as membership")
    void shouldAddExistingUserDirectly() {
        User existingUser = new User();
        existingUser.setId(UUID.randomUUID());
        existingUser.setEmail("member@example.com");

        Membership membership = new Membership();
        membership.setId(UUID.randomUUID());

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(invitedBy);
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE)).thenReturn(Optional.of(role));
        when(userRepository.findByEmail("member@example.com")).thenReturn(Optional.of(existingUser));
        when(membershipService.add(organizationId, null, "member@example.com", OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .thenReturn(membership);

        OrganizationInviteService.CreateInviteResult result = organizationInviteService.create(
                organizationId,
                "Member@Example.com",
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE
        );

        assertThat(result.type()).isEqualTo(OrganizationInviteService.CreateInviteResult.Type.MEMBERSHIP);
        assertThat(result.membership()).isSameAs(membership);
        assertThat(result.invite()).isNull();

        verify(orgAuthorizationService).requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_INVITE);
        verify(organizationInviteTokenService, never()).issueToken(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("Should create pending invite and send email for unknown user")
    void shouldCreatePendingInviteForUnknownUser() {
        OrganizationInvite invite = new OrganizationInvite();
        invite.setId(UUID.randomUUID());
        invite.setEmail("new@example.com");
        invite.setStatus(OrganizationInviteStatus.PENDING);

        EmailMessage emailMessage = new EmailMessage(
                "new@example.com",
                "Subject",
                "mail/organization-invite",
                java.util.Map.of()
        );

        when(orgAuthorizationService.requireCurrentUser()).thenReturn(invitedBy);
        when(organizationRepository.findById(organizationId)).thenReturn(Optional.of(organization));
        when(roleRepository.findByCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE)).thenReturn(Optional.of(role));
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(organizationInviteTokenService.issueToken(any(OrganizationInvite.class)))
                .thenReturn(new OrganizationInviteTokenService.IssuedInviteToken("raw-token", invite));
        when(emailService.forOrganizationInvite(
                "new@example.com",
                "Acme Corp",
                "Owner User",
                "raw-token"
        )).thenReturn(emailMessage);

        OrganizationInviteService.CreateInviteResult result = organizationInviteService.create(
                organizationId,
                "new@example.com",
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE
        );

        assertThat(result.type()).isEqualTo(OrganizationInviteService.CreateInviteResult.Type.INVITE);
        assertThat(result.invite()).isSameAs(invite);
        assertThat(result.membership()).isNull();

        verify(organizationInviteTokenService).revokePendingInvite(organizationId, "new@example.com");

        ArgumentCaptor<OrganizationInvite> inviteCaptor = ArgumentCaptor.forClass(OrganizationInvite.class);
        verify(organizationInviteTokenService).issueToken(inviteCaptor.capture());

        OrganizationInvite capturedInvite = inviteCaptor.getValue();
        assertThat(capturedInvite.getOrganization()).isEqualTo(organization);
        assertThat(capturedInvite.getEmail()).isEqualTo("new@example.com");
        assertThat(capturedInvite.getRole()).isEqualTo(role);
        assertThat(capturedInvite.getInvitedByUser()).isEqualTo(invitedBy);
        assertThat(capturedInvite.getStatus()).isEqualTo(OrganizationInviteStatus.PENDING);

        verify(eventPublisher).publishEvent(new SendEmailEvent(emailMessage));
        verify(membershipService, never()).add(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Should accept invite by creating membership and marking invite accepted")
    void shouldAcceptInvite() {
        Organization organizationEntity = new Organization();
        organizationEntity.setId(organizationId);

        Role inviteRole = new Role();
        inviteRole.setCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        OrganizationInvite invite = new OrganizationInvite();
        invite.setEmail("new@example.com");
        invite.setOrganization(organizationEntity);
        invite.setRole(inviteRole);

        User registeredUser = new User();
        registeredUser.setId(UUID.randomUUID());
        registeredUser.setEmail("new@example.com");

        organizationInviteService.acceptInvite(invite, registeredUser);

        verify(membershipService).createFromInvite(registeredUser, organizationEntity, inviteRole);
        verify(organizationInviteTokenService).markAccepted(invite, registeredUser);
    }

    @Test
    @DisplayName("Should return invite registration details for valid token")
    void shouldReturnInviteRegistrationDetails() {
        Organization organizationEntity = new Organization();
        organizationEntity.setName("Acme Corp");

        Role inviteRole = new Role();
        inviteRole.setCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        OrganizationInvite invite = new OrganizationInvite();
        invite.setEmail("new@example.com");
        invite.setOrganization(organizationEntity);
        invite.setRole(inviteRole);
        invite.setExpiresAt(LocalDateTime.now().plusDays(7));

        when(organizationInviteTokenService.validateToken("raw-token")).thenReturn(invite);

        OrganizationInviteService.InviteRegistrationDetails details =
                organizationInviteService.validateForRegistration("raw-token");

        assertThat(details.email()).isEqualTo("new@example.com");
        assertThat(details.organizationName()).isEqualTo("Acme Corp");
        assertThat(details.roleCode()).isEqualTo(OrganizationRoleSeeder.ORG_DEVELOPER_CODE);
        assertThat(details.expiresAt()).isEqualTo(invite.getExpiresAt());
    }
}
