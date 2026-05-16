package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.repository.PermissionRepository;
import com.ga.gatekeeper.repository.RolePermissionRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "app.run-seeders=true")
@Transactional
class RbacSeederIntegrationTest {

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private PermissionSeeder permissionSeeder;

    @Autowired
    private RolePermissionSeeder rolePermissionSeeder;

    @Test
    @DisplayName("Should seed all MVP permissions except deferred codes")
    void shouldSeedAllMvpPermissions() {
        assertThat(permissionRepository.count()).isEqualTo(35);
        assertThat(permissionRepository.existsByCode(PermissionCodes.PLATFORM_AUDIT_VIEW)).isFalse();
        assertThat(permissionRepository.existsByCode(PermissionCodes.ORG_API_KEYS_ROTATE)).isFalse();
    }

    @Test
    @DisplayName("Should seed PLATFORM_STAFF role")
    void shouldSeedPlatformStaffRole() {
        Role staffRole = roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_STAFF_CODE).orElseThrow();
        assertThat(staffRole.getScopeType()).isEqualTo(ScopeType.PLATFORM);
        assertThat(staffRole.isSystemRole()).isTrue();
    }

    @Test
    @DisplayName("Should assign expected permissions to each role")
    void shouldAssignExpectedPermissionsToEachRole() {
        assertRolePermissions(
                PlatformRoleSeeder.PLATFORM_ADMIN_CODE,
                Set.of(
                        PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW,
                        PermissionCodes.PLATFORM_ORGANIZATIONS_SUSPEND,
                        PermissionCodes.PLATFORM_USERS_VIEW,
                        PermissionCodes.PLATFORM_USERS_SUSPEND,
                        PermissionCodes.PLATFORM_ROLES_VIEW,
                        PermissionCodes.PLATFORM_ROLES_MANAGE,
                        PermissionCodes.PLATFORM_LOGS_VIEW,
                        PermissionCodes.PLATFORM_ANALYTICS_VIEW,
                        PermissionCodes.PLATFORM_SUPPORT_INSPECT
                )
        );

        assertRolePermissions(
                PlatformRoleSeeder.PLATFORM_STAFF_CODE,
                Set.of(
                        PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW,
                        PermissionCodes.PLATFORM_USERS_VIEW,
                        PermissionCodes.PLATFORM_LOGS_VIEW,
                        PermissionCodes.PLATFORM_ANALYTICS_VIEW,
                        PermissionCodes.PLATFORM_SUPPORT_INSPECT
                )
        );

        assertRolePermissions(
                OrganizationRoleSeeder.ORG_OWNER_CODE,
                Set.of(
                        PermissionCodes.ORG_SETTINGS_VIEW,
                        PermissionCodes.ORG_SETTINGS_UPDATE,
                        PermissionCodes.ORG_MEMBERS_VIEW,
                        PermissionCodes.ORG_MEMBERS_INVITE,
                        PermissionCodes.ORG_MEMBERS_REMOVE,
                        PermissionCodes.ORG_MEMBERS_ROLES_ASSIGN,
                        PermissionCodes.ORG_SERVICES_VIEW,
                        PermissionCodes.ORG_SERVICES_CREATE,
                        PermissionCodes.ORG_SERVICES_UPDATE,
                        PermissionCodes.ORG_SERVICES_DEACTIVATE,
                        PermissionCodes.ORG_ROUTE_RULES_VIEW,
                        PermissionCodes.ORG_ROUTE_RULES_CREATE,
                        PermissionCodes.ORG_ROUTE_RULES_UPDATE,
                        PermissionCodes.ORG_ROUTE_RULES_DEACTIVATE,
                        PermissionCodes.ORG_API_CONSUMERS_VIEW,
                        PermissionCodes.ORG_API_CONSUMERS_CREATE,
                        PermissionCodes.ORG_API_CONSUMERS_UPDATE,
                        PermissionCodes.ORG_API_CONSUMERS_DEACTIVATE,
                        PermissionCodes.ORG_API_KEYS_VIEW,
                        PermissionCodes.ORG_API_KEYS_CREATE,
                        PermissionCodes.ORG_API_KEYS_REVOKE,
                        PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE,
                        PermissionCodes.ORG_RATE_LIMITS_VIEW,
                        PermissionCodes.ORG_RATE_LIMITS_MANAGE,
                        PermissionCodes.ORG_USAGE_LOGS_VIEW,
                        PermissionCodes.ORG_ANALYTICS_VIEW
                )
        );

        assertRolePermissions(
                OrganizationRoleSeeder.ORG_DEVELOPER_CODE,
                Set.of(
                        PermissionCodes.ORG_SETTINGS_VIEW,
                        PermissionCodes.ORG_SERVICES_VIEW,
                        PermissionCodes.ORG_SERVICES_CREATE,
                        PermissionCodes.ORG_SERVICES_UPDATE,
                        PermissionCodes.ORG_ROUTE_RULES_VIEW,
                        PermissionCodes.ORG_ROUTE_RULES_CREATE,
                        PermissionCodes.ORG_ROUTE_RULES_UPDATE,
                        PermissionCodes.ORG_API_CONSUMERS_VIEW,
                        PermissionCodes.ORG_API_CONSUMERS_CREATE,
                        PermissionCodes.ORG_API_CONSUMERS_UPDATE,
                        PermissionCodes.ORG_API_KEYS_VIEW,
                        PermissionCodes.ORG_API_KEYS_CREATE,
                        PermissionCodes.ORG_API_KEYS_REVOKE,
                        PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE,
                        PermissionCodes.ORG_RATE_LIMITS_VIEW,
                        PermissionCodes.ORG_RATE_LIMITS_MANAGE,
                        PermissionCodes.ORG_USAGE_LOGS_VIEW,
                        PermissionCodes.ORG_ANALYTICS_VIEW
                )
        );

        assertRolePermissions(
                OrganizationRoleSeeder.ORG_VIEWER_CODE,
                Set.of(
                        PermissionCodes.ORG_SETTINGS_VIEW,
                        PermissionCodes.ORG_SERVICES_VIEW,
                        PermissionCodes.ORG_ROUTE_RULES_VIEW,
                        PermissionCodes.ORG_API_CONSUMERS_VIEW,
                        PermissionCodes.ORG_API_KEYS_VIEW,
                        PermissionCodes.ORG_RATE_LIMITS_VIEW,
                        PermissionCodes.ORG_USAGE_LOGS_VIEW,
                        PermissionCodes.ORG_ANALYTICS_VIEW
                )
        );
    }

    @Test
    @DisplayName("Should be idempotent on second seeder run")
    void shouldBeIdempotentOnSecondSeederRun() {
        long permissionCount = permissionRepository.count();
        long rolePermissionCount = rolePermissionRepository.count();

        permissionSeeder.seed();
        rolePermissionSeeder.seed();

        assertThat(permissionRepository.count()).isEqualTo(permissionCount);
        assertThat(rolePermissionRepository.count()).isEqualTo(rolePermissionCount);
    }

    @Test
    @DisplayName("Should reject scope-type mismatches during role-permission assignment")
    void shouldRejectScopeTypeMismatches() {
        Role platformAdmin = roleRepository.findByCode(PlatformRoleSeeder.PLATFORM_ADMIN_CODE).orElseThrow();
        var orgPermission = permissionRepository.findByCode(PermissionCodes.ORG_SETTINGS_VIEW).orElseThrow();

        assertThatThrownBy(() -> RolePermissionSeeder.validateScopeMatch(platformAdmin, orgPermission))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Scope type mismatch");
    }

    private void assertRolePermissions(String roleCode, Set<String> expectedPermissionCodes) {
        Role role = roleRepository.findByCode(roleCode).orElseThrow();
        Set<String> actualPermissionCodes = rolePermissionRepository.findPermissionCodesByRoleId(role.getId());
        assertThat(actualPermissionCodes).containsExactlyInAnyOrderElementsOf(expectedPermissionCodes);
    }
}
