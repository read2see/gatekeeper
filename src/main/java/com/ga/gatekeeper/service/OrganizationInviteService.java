package com.ga.gatekeeper.service;

import com.ga.gatekeeper.event.EmailMessage;
import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.exception.InvalidOrganizationRoleException;
import com.ga.gatekeeper.exception.OrganizationNotFoundException;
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
import jakarta.transaction.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Service
public class OrganizationInviteService {

    private final OrgAuthorizationService orgAuthorizationService;
    private final MembershipService membershipService;
    private final OrganizationInviteTokenService organizationInviteTokenService;
    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RoleAssignmentValidator roleAssignmentValidator;
    private final EmailService emailService;
    private final ApplicationEventPublisher eventPublisher;

    public OrganizationInviteService(
            OrgAuthorizationService orgAuthorizationService,
            MembershipService membershipService,
            OrganizationInviteTokenService organizationInviteTokenService,
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            RoleRepository roleRepository,
            RoleAssignmentValidator roleAssignmentValidator,
            EmailService emailService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.membershipService = membershipService;
        this.organizationInviteTokenService = organizationInviteTokenService;
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.roleAssignmentValidator = roleAssignmentValidator;
        this.emailService = emailService;
        this.eventPublisher = eventPublisher;
    }

    public record CreateInviteResult(Type type, Membership membership, OrganizationInvite invite) {
        public enum Type {
            MEMBERSHIP,
            INVITE
        }
    }

    public record InviteRegistrationDetails(
            String email,
            String organizationName,
            String roleCode,
            LocalDateTime expiresAt
    ) {}

    @Transactional
    public CreateInviteResult create(UUID organizationId, String email, String roleCode) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_INVITE);
        User invitedBy = orgAuthorizationService.requireCurrentUser();
        String normalizedEmail = normalizeEmail(email);
        Role role = resolveOrganizationRole(roleCode);
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(OrganizationNotFoundException::new);

        Optional<User> existingUser = userRepository.findByEmail(normalizedEmail)
                .filter(user -> user.getDeletedAt() == null);

        if (existingUser.isPresent()) {
            Membership membership = membershipService.add(organizationId, null, normalizedEmail, roleCode);
            return new CreateInviteResult(CreateInviteResult.Type.MEMBERSHIP, membership, null);
        }

        organizationInviteTokenService.revokePendingInvite(organizationId, normalizedEmail);

        OrganizationInvite invite = new OrganizationInvite();
        invite.setOrganization(organization);
        invite.setEmail(normalizedEmail);
        invite.setRole(role);
        invite.setInvitedByUser(invitedBy);
        invite.setStatus(OrganizationInviteStatus.PENDING);

        OrganizationInviteTokenService.IssuedInviteToken issuedToken =
                organizationInviteTokenService.issueToken(invite);

        sendInviteEmail(organization, invitedBy, normalizedEmail, issuedToken.rawToken());

        return new CreateInviteResult(CreateInviteResult.Type.INVITE, null, issuedToken.persisted());
    }

    public InviteRegistrationDetails validateForRegistration(String rawToken) {
        OrganizationInvite invite = organizationInviteTokenService.validateToken(rawToken);

        return new InviteRegistrationDetails(
                invite.getEmail(),
                invite.getOrganization().getName(),
                invite.getRole().getCode(),
                invite.getExpiresAt()
        );
    }

    @Transactional
    public void acceptInvite(OrganizationInvite invite, User user) {
        membershipService.createFromInvite(user, invite.getOrganization(), invite.getRole());
        organizationInviteTokenService.markAccepted(invite, user);
    }

    private void sendInviteEmail(
            Organization organization,
            User invitedBy,
            String email,
            String rawToken
    ) {
        EmailMessage emailMessage = emailService.forOrganizationInvite(
                email,
                organization.getName(),
                invitedBy.getFullName(),
                rawToken
        );
        eventPublisher.publishEvent(new SendEmailEvent(emailMessage));
    }

    private Role resolveOrganizationRole(String roleCode) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new InvalidOrganizationRoleException("Unknown role code: " + roleCode));

        try {
            roleAssignmentValidator.validateOrganizationRole(role);
        } catch (IllegalArgumentException ex) {
            throw new InvalidOrganizationRoleException(ex.getMessage());
        }

        return role;
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
