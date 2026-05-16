package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.seed.OrganizationRoleSeeder;
import com.ga.gatekeeper.seed.PlatformRoleSeeder;
import com.ga.gatekeeper.service.RoleAssignmentValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "app.run-seeders=true")
@Transactional
class RoleScopeAssignmentIntegrationTest {

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserPlatformRoleRepository userPlatformRoleRepository;

    @Autowired
    private MembershipRepository membershipRepository;

    @Autowired
    private RoleAssignmentValidator roleAssignmentValidator;

    @Test
    @DisplayName("Should reject assigning organization role to platform user assignment")
    void shouldRejectOrganizationRoleForPlatformAssignment() {
        Role orgOwner = roleRepository.findByCode(OrganizationRoleSeeder.ORG_OWNER_CODE).orElseThrow();
        User user = createUser("scope-platform-user@example.com");

        assertThatThrownBy(() -> roleAssignmentValidator.validatePlatformRole(orgOwner))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Role must be a platform role");

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(orgOwner);

        assertThatThrownBy(() -> {
            roleAssignmentValidator.validatePlatformRole(assignment.getRole());
            userPlatformRoleRepository.save(assignment);
        })
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Role must be a platform role");
    }

    @Test
    @DisplayName("Should reject assigning platform role to organization membership")
    void shouldRejectPlatformRoleForOrganizationMembership() {
        Role platformAdmin = roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_ADMIN_CODE).orElseThrow();
        User user = createUser("scope-org-user@example.com");
        Organization organization = createOrganization("Scope Test Org", "scope-test-org");

        assertThatThrownBy(() -> roleAssignmentValidator.validateOrganizationRole(platformAdmin))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Role must be an organization role");

        Membership membership = new Membership();
        membership.setUser(user);
        membership.setOrganization(organization);
        membership.setRole(platformAdmin);
        membership.setStatus(MembershipStatus.ACTIVE);

        assertThatThrownBy(() -> {
            roleAssignmentValidator.validateOrganizationRole(membership.getRole());
            membershipRepository.save(membership);
        })
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Role must be an organization role");
    }

    @Test
    @DisplayName("Should accept valid scope assignments for platform and organization roles")
    void shouldAcceptValidScopeAssignments() {
        Role platformStaff = roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_STAFF_CODE).orElseThrow();
        Role orgDeveloper = roleRepository.findByCode(OrganizationRoleSeeder.ORG_DEVELOPER_CODE).orElseThrow();
        User platformUser = createUser("scope-valid-platform@example.com");
        User orgUser = createUser("scope-valid-org@example.com");
        Organization organization = createOrganization("Valid Scope Org", "valid-scope-org");

        assertThatCode(() -> roleAssignmentValidator.validatePlatformRole(platformStaff))
                .doesNotThrowAnyException();
        assertThatCode(() -> roleAssignmentValidator.validateOrganizationRole(orgDeveloper))
                .doesNotThrowAnyException();

        UserPlatformRole platformAssignment = new UserPlatformRole();
        platformAssignment.setUser(platformUser);
        platformAssignment.setRole(platformStaff);
        roleAssignmentValidator.validatePlatformRole(platformAssignment.getRole());
        userPlatformRoleRepository.save(platformAssignment);

        Membership membership = new Membership();
        membership.setUser(orgUser);
        membership.setOrganization(organization);
        membership.setRole(orgDeveloper);
        membership.setStatus(MembershipStatus.ACTIVE);
        roleAssignmentValidator.validateOrganizationRole(membership.getRole());
        membershipRepository.save(membership);
    }

    private User createUser(String email) {
        User user = new User();
        user.setEmail(email);
        user.setPassword("hash");
        user.setFullName("Scope Test User");
        user.setActive(true);
        user.setEmailVerified(true);
        return userRepository.save(user);
    }

    private Organization createOrganization(String name, String slug) {
        Organization organization = new Organization();
        organization.setName(name);
        organization.setSlug(slug);
        return organizationRepository.save(organization);
    }
}
