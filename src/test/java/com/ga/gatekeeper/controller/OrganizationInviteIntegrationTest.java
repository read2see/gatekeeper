package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.event.SendEmailEvent;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.OrganizationInvite;
import com.ga.gatekeeper.model.OrganizationInviteStatus;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.TokenType;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationInviteRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.repository.UserTokenRepository;
import com.ga.gatekeeper.security.JwtUtils;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import com.ga.gatekeeper.seed.PlatformRoleSeeder;
import com.ga.gatekeeper.service.OrganizationInviteTokenService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(OrganizationInviteIntegrationTest.EmailCaptureConfig.class)
@TestPropertySource(properties = "app.mail.frontend-base-url=http://localhost:3000")
class OrganizationInviteIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private MembershipRepository membershipRepository;

    @Autowired
    private OrganizationInviteRepository organizationInviteRepository;

    @Autowired
    private UserTokenRepository userTokenRepository;

    @Autowired
    private OrganizationInviteTokenService organizationInviteTokenService;

    @Autowired
    private CapturingEmailListener capturingEmailListener;

    @BeforeEach
    void setUp() {
        capturingEmailListener.clear();
    }

    @Test
    @DisplayName("Should create pending invite and publish organization invite email for unknown user")
    void shouldCreatePendingInviteForUnknownUser() throws Exception {
        Cookie ownerCookie = loginUser("invite-unknown-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Unknown Org", "invite-unknown-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "unknown-invitee@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("INVITE"))
                .andExpect(jsonPath("$.membership").doesNotExist())
                .andExpect(jsonPath("$.invite.id").value(notNullValue()))
                .andExpect(jsonPath("$.invite.email").value("unknown-invitee@example.com"))
                .andExpect(jsonPath("$.invite.role_code").value(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .andExpect(jsonPath("$.invite.status").value("PENDING"))
                .andExpect(jsonPath("$.invite.expires_at").value(notNullValue()));

        OrganizationInvite invite = organizationInviteRepository
                .findByOrganizationIdAndEmailAndStatus(
                        organizationId,
                        "unknown-invitee@example.com",
                        OrganizationInviteStatus.PENDING
                )
                .orElseThrow();

        assertThat(invite.getTokenHash()).isNotBlank();
        assertThat(organizationInviteEmailEvents()).hasSize(1);

        SendEmailEvent emailEvent = organizationInviteEmailEvents().get(0);
        assertThat(emailEvent.message().to()).isEqualTo("unknown-invitee@example.com");
        assertThat(emailEvent.message().templateName()).isEqualTo("mail/organization-invite");
        assertThat(emailEvent.message().variables().get("organizationName")).isEqualTo("Invite Unknown Org");
    }

    @Test
    @DisplayName("Should add existing non-member directly as membership without creating invite")
    void shouldAddExistingNonMemberDirectly() throws Exception {
        Cookie ownerCookie = loginUser("invite-existing-owner@example.com");
        loginUser("invite-existing-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Existing Org", "invite-existing-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "invite-existing-dev@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("MEMBERSHIP"))
                .andExpect(jsonPath("$.invite").doesNotExist())
                .andExpect(jsonPath("$.membership.email").value("invite-existing-dev@example.com"))
                .andExpect(jsonPath("$.membership.role_code").value(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .andExpect(jsonPath("$.membership.status").value("ACTIVE"));

        assertThat(organizationInviteRepository.findAll()).isEmpty();
        assertThat(organizationInviteEmailEvents()).isEmpty();
    }

    @Test
    @DisplayName("Should reactivate removed member when inviting existing user")
    void shouldReactivateRemovedMemberWhenInvitingExistingUser() throws Exception {
        Cookie ownerCookie = loginUser("invite-reactivate-owner@example.com");
        loginUser("invite-reactivate-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Reactivate Org", "invite-reactivate-org");
        addOrgMember("invite-reactivate-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        Membership developerMembership = findMembership("invite-reactivate-dev@example.com", organizationId);
        developerMembership.setStatus(MembershipStatus.REMOVED);
        membershipRepository.save(developerMembership);

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "invite-reactivate-dev@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("MEMBERSHIP"))
                .andExpect(jsonPath("$.membership.id").value(developerMembership.getId().toString()))
                .andExpect(jsonPath("$.membership.role_code").value(OrganizationRoleSeeder.ORG_VIEWER_CODE))
                .andExpect(jsonPath("$.membership.status").value("ACTIVE"));
    }

    @Test
    @DisplayName("Should return 409 when inviting existing active member")
    void shouldRejectDuplicateActiveMember() throws Exception {
        Cookie ownerCookie = loginUser("invite-dup-owner@example.com");
        loginUser("invite-dup-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Dup Org", "invite-dup-org");
        addOrgMember("invite-dup-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "invite-dup-dev@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    @DisplayName("Should deny ORG_DEVELOPER from creating invites")
    void shouldDenyDeveloperFromCreatingInvites() throws Exception {
        Cookie ownerCookie = loginUser("invite-perm-dev-owner@example.com");
        Cookie developerCookie = loginUser("invite-perm-dev@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Perm Dev Org", "invite-perm-dev-org");
        addOrgMember("invite-perm-dev@example.com", organizationId, OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(developerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "new-invitee@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should deny non-member from creating invites")
    void shouldDenyNonMemberFromCreatingInvites() throws Exception {
        Cookie ownerCookie = loginUser("invite-perm-outsider-owner@example.com");
        Cookie outsiderCookie = loginUser("invite-perm-outsider@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Perm Outsider Org", "invite-perm-outsider-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(outsiderCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "new-outsider-invitee@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @DisplayName("Should return 401 when creating invite without authentication")
    void shouldRejectUnauthenticatedInviteCreation() throws Exception {
        UUID organizationId = UUID.randomUUID();

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "nobody@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should return 400 when invite role code is invalid")
    void shouldRejectInvalidRoleCode() throws Exception {
        Cookie ownerCookie = loginUser("invite-invalid-role-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Invalid Role Org", "invite-invalid-role-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "invalid-role-invitee@example.com",
                                  "role_code": "NOT_A_ROLE"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.role_code").exists());
    }

    @Test
    @DisplayName("Should return 400 when invite role code is not an organization role")
    void shouldRejectNonOrganizationRoleCode() throws Exception {
        Cookie ownerCookie = loginUser("invite-platform-role-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Platform Role Org", "invite-platform-role-org");

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "platform-role-invitee@example.com",
                                  "role_code": "%s"
                                }
                                """.formatted(PlatformRoleSeeder.PLATFORM_ADMIN_CODE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.role_code").exists());
    }

    @Test
    @DisplayName("Should revoke prior pending invite and issue new token on resend")
    void shouldResendInviteForSameEmail() throws Exception {
        Cookie ownerCookie = loginUser("invite-resend-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Resend Org", "invite-resend-org");

        MvcResult firstResult = mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "resend-invitee@example.com",
                                  "role_code": "ORG_DEVELOPER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        UUID firstInviteId = extractInviteIdFromResult(firstResult);
        OrganizationInvite firstInvite = organizationInviteRepository.findById(firstInviteId).orElseThrow();
        String firstTokenHash = firstInvite.getTokenHash();

        mockMvc.perform(post("/api/organizations/{organizationId}/invites", organizationId)
                        .cookie(ownerCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "resend-invitee@example.com",
                                  "role_code": "ORG_VIEWER"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("INVITE"))
                .andExpect(jsonPath("$.invite.role_code").value(OrganizationRoleSeeder.ORG_VIEWER_CODE));

        OrganizationInvite revokedInvite = organizationInviteRepository.findById(firstInviteId).orElseThrow();
        assertThat(revokedInvite.getStatus()).isEqualTo(OrganizationInviteStatus.REVOKED);

        OrganizationInvite pendingInvite = organizationInviteRepository
                .findByOrganizationIdAndEmailAndStatus(
                        organizationId,
                        "resend-invitee@example.com",
                        OrganizationInviteStatus.PENDING
                )
                .orElseThrow();

        assertThat(pendingInvite.getId()).isNotEqualTo(firstInviteId);
        assertThat(pendingInvite.getTokenHash()).isNotEqualTo(firstTokenHash);
        assertThat(organizationInviteEmailEvents()).hasSize(2);
    }

    @Test
    @DisplayName("Should return invite metadata for valid token")
    void shouldReturnInviteMetadataForValidToken() throws Exception {
        Cookie ownerCookie = loginUser("invite-validate-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Validate Org", "invite-validate-org");
        String rawToken = issueInvite(
                "validate-invitee@example.com",
                organizationId,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE,
                userRepository.findByEmail("invite-validate-owner@example.com").orElseThrow()
        );

        mockMvc.perform(get("/api/auth/invite").param("token", rawToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("validate-invitee@example.com"))
                .andExpect(jsonPath("$.organization_name").value("Invite Validate Org"))
                .andExpect(jsonPath("$.role_code").value(OrganizationRoleSeeder.ORG_DEVELOPER_CODE))
                .andExpect(jsonPath("$.expires_at").value(notNullValue()));
    }

    @Test
    @DisplayName("Should register invited user as verified with membership and accepted invite")
    void shouldRegisterInvitedUserWithMembership() throws Exception {
        Cookie ownerCookie = loginUser("invite-register-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Register Org", "invite-register-org");
        String rawToken = issueInvite(
                "register-invitee@example.com",
                organizationId,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE,
                userRepository.findByEmail("invite-register-owner@example.com").orElseThrow()
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "register-invitee@example.com",
                                  "password": "password123",
                                  "full_name": "Register Invitee",
                                  "invite_token": "%s"
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("register-invitee@example.com"))
                .andExpect(jsonPath("$.full_name").value("Register Invitee"));

        User user = userRepository.findByEmail("register-invitee@example.com").orElseThrow();
        assertThat(user.isEmailVerified()).isTrue();
        assertThat(userTokenRepository.findFirstByUserAndTypeOrderByCreatedAtDesc(user, TokenType.EMAIL_VERIFICATION))
                .isEmpty();

        Membership membership = membershipRepository
                .findByUserIdAndOrganizationId(user.getId(), organizationId)
                .orElseThrow();
        assertThat(membership.getStatus()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(membership.getRole().getCode()).isEqualTo(OrganizationRoleSeeder.ORG_DEVELOPER_CODE);

        OrganizationInvite invite = organizationInviteRepository
                .findByOrganizationIdAndEmailAndStatus(
                        organizationId,
                        "register-invitee@example.com",
                        OrganizationInviteStatus.ACCEPTED
                )
                .orElseThrow();
        assertThat(invite.getAcceptedByUser().getId()).isEqualTo(user.getId());
        assertThat(invite.getAcceptedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should reject invite registration when email does not match invite")
    void shouldRejectInviteRegistrationWithEmailMismatch() throws Exception {
        Cookie ownerCookie = loginUser("invite-mismatch-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Mismatch Org", "invite-mismatch-org");
        String rawToken = issueInvite(
                "mismatch-invitee@example.com",
                organizationId,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE,
                userRepository.findByEmail("invite-mismatch-owner@example.com").orElseThrow()
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "other@example.com",
                                  "password": "password123",
                                  "full_name": "Other User",
                                  "invite_token": "%s"
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.field_errors.email").value("Email does not match the invite"));

        assertThat(userRepository.findByEmail("other@example.com")).isEmpty();
    }

    @Test
    @DisplayName("Should reject registration with expired invite token")
    void shouldRejectExpiredInviteToken() throws Exception {
        Cookie ownerCookie = loginUser("invite-expired-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Expired Org", "invite-expired-org");
        String rawToken = issueInvite(
                "expired-invitee@example.com",
                organizationId,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE,
                userRepository.findByEmail("invite-expired-owner@example.com").orElseThrow()
        );

        OrganizationInvite invite = organizationInviteRepository
                .findByOrganizationIdAndEmailAndStatus(
                        organizationId,
                        "expired-invitee@example.com",
                        OrganizationInviteStatus.PENDING
                )
                .orElseThrow();
        invite.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        organizationInviteRepository.save(invite);

        mockMvc.perform(get("/api/auth/invite").param("token", rawToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid or expired token"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "expired-invitee@example.com",
                                  "password": "password123",
                                  "full_name": "Expired Invitee",
                                  "invite_token": "%s"
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid or expired token"));
    }

    @Test
    @DisplayName("Should reject already used invite token")
    void shouldRejectAlreadyUsedInviteToken() throws Exception {
        Cookie ownerCookie = loginUser("invite-used-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Used Org", "invite-used-org");
        String rawToken = issueInvite(
                "used-invitee@example.com",
                organizationId,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE,
                userRepository.findByEmail("invite-used-owner@example.com").orElseThrow()
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "used-invitee@example.com",
                                  "password": "password123",
                                  "full_name": "Used Invitee",
                                  "invite_token": "%s"
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/auth/invite").param("token", rawToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid or expired token"));
    }

    @Test
    @DisplayName("Should allow invited user to login immediately without email verification")
    void shouldAllowInvitedUserToLoginImmediately() throws Exception {
        Cookie ownerCookie = loginUser("invite-login-owner@example.com");
        UUID organizationId = createOrganization(ownerCookie, "Invite Login Org", "invite-login-org");
        String rawToken = issueInvite(
                "login-invitee@example.com",
                organizationId,
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE,
                userRepository.findByEmail("invite-login-owner@example.com").orElseThrow()
        );

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "login-invitee@example.com",
                                  "password": "password123",
                                  "full_name": "Login Invitee",
                                  "invite_token": "%s"
                                }
                                """.formatted(rawToken)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "login-invitee@example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().exists("Set-Cookie"))
                .andExpect(cookie().exists(JwtUtils.ACCESS_TOKEN_COOKIE_NAME))
                .andExpect(jsonPath("$.email").value("login-invitee@example.com"));
    }

    private List<SendEmailEvent> organizationInviteEmailEvents() {
        return capturingEmailListener.getEvents().stream()
                .filter(event -> "mail/organization-invite".equals(event.message().templateName()))
                .toList();
    }

    private String issueInvite(String email, UUID organizationId, String roleCode, User invitedBy) {
        Organization organization = organizationRepository.findById(organizationId).orElseThrow();
        Role role = roleRepository.findByCode(roleCode).orElseThrow();

        OrganizationInvite invite = new OrganizationInvite();
        invite.setOrganization(organization);
        invite.setEmail(email.trim().toLowerCase());
        invite.setRole(role);
        invite.setInvitedByUser(invitedBy);
        invite.setStatus(OrganizationInviteStatus.PENDING);

        return organizationInviteTokenService.issueToken(invite).rawToken();
    }

    private Cookie loginUser(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123",
                                  "full_name": "Test User"
                                }
                                """.formatted(email)))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "password123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(JwtUtils.ACCESS_TOKEN_COOKIE_NAME))
                .andReturn();

        return loginResult.getResponse().getCookie(JwtUtils.ACCESS_TOKEN_COOKIE_NAME);
    }

    private UUID createOrganization(Cookie authCookie, String name, String slug) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/organizations")
                        .cookie(authCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "slug": "%s"
                                }
                                """.formatted(name, slug)))
                .andExpect(status().isCreated())
                .andReturn();

        return extractIdFromResponse(result.getResponse().getContentAsString());
    }

    private void addOrgMember(String email, UUID organizationId, String roleCode) {
        User user = userRepository.findByEmail(email).orElseThrow();
        Organization organization = organizationRepository.findById(organizationId).orElseThrow();
        Role role = roleRepository.findByCode(roleCode).orElseThrow();

        Membership membership = new Membership();
        membership.setUser(user);
        membership.setOrganization(organization);
        membership.setRole(role);
        membership.setStatus(MembershipStatus.ACTIVE);
        membershipRepository.save(membership);
    }

    private Membership findMembership(String email, UUID organizationId) {
        User user = userRepository.findByEmail(email).orElseThrow();
        return membershipRepository.findByUserIdAndOrganizationId(user.getId(), organizationId).orElseThrow();
    }

    private static UUID extractIdFromResponse(String responseBody) {
        String idField = "\"id\":\"";
        int start = responseBody.indexOf(idField) + idField.length();
        int end = responseBody.indexOf('"', start);
        return UUID.fromString(responseBody.substring(start, end));
    }

    private static UUID extractInviteIdFromResult(MvcResult result) throws Exception {
        String responseBody = result.getResponse().getContentAsString();
        String idField = "\"invite\":{\"id\":\"";
        int start = responseBody.indexOf(idField);
        if (start < 0) {
            throw new IllegalStateException("Invite id not found in response: " + responseBody);
        }
        start += idField.length();
        int end = responseBody.indexOf('"', start);
        return UUID.fromString(responseBody.substring(start, end));
    }

    @TestConfiguration
    static class EmailCaptureConfig {

        @Bean
        CapturingEmailListener capturingEmailListener() {
            return new CapturingEmailListener();
        }
    }

    static class CapturingEmailListener {

        private final List<SendEmailEvent> events = new CopyOnWriteArrayList<>();

        @EventListener
        public void capture(SendEmailEvent event) {
            events.add(event);
        }

        void clear() {
            events.clear();
        }

        List<SendEmailEvent> getEvents() {
            return List.copyOf(events);
        }
    }
}
