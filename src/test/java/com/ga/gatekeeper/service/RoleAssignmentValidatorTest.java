package com.ga.gatekeeper.service;

import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RoleAssignmentValidatorTest {

    private RoleAssignmentValidator roleAssignmentValidator;

    @BeforeEach
    void setUp() {
        roleAssignmentValidator = new RoleAssignmentValidator();
    }

    @Test
    @DisplayName("validatePlatformRole accepts platform-scoped roles")
    void validatePlatformRoleAcceptsPlatformRole() {
        Role role = roleWithScope(ScopeType.PLATFORM);

        assertThatCode(() -> roleAssignmentValidator.validatePlatformRole(role))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("validatePlatformRole rejects organization-scoped roles")
    void validatePlatformRoleRejectsOrganizationRole() {
        Role role = roleWithScope(ScopeType.ORGANIZATION);

        assertThatThrownBy(() -> roleAssignmentValidator.validatePlatformRole(role))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Role must be a platform role");
    }

    @Test
    @DisplayName("validateOrganizationRole accepts organization-scoped roles")
    void validateOrganizationRoleAcceptsOrganizationRole() {
        Role role = roleWithScope(ScopeType.ORGANIZATION);

        assertThatCode(() -> roleAssignmentValidator.validateOrganizationRole(role))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("validateOrganizationRole rejects platform-scoped roles")
    void validateOrganizationRoleRejectsPlatformRole() {
        Role role = roleWithScope(ScopeType.PLATFORM);

        assertThatThrownBy(() -> roleAssignmentValidator.validateOrganizationRole(role))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Role must be an organization role");
    }

    @Test
    @DisplayName("validatePlatformRole rejects null role")
    void validatePlatformRoleRejectsNullRole() {
        assertThatThrownBy(() -> roleAssignmentValidator.validatePlatformRole(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("validateOrganizationRole rejects null role")
    void validateOrganizationRoleRejectsNullRole() {
        assertThatThrownBy(() -> roleAssignmentValidator.validateOrganizationRole(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Role roleWithScope(ScopeType scopeType) {
        Role role = new Role();
        role.setScopeType(scopeType);
        return role;
    }
}
