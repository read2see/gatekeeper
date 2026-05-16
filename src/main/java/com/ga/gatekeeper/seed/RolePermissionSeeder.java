package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.Permission;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.RolePermission;
import com.ga.gatekeeper.model.RolePermissionId;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.repository.PermissionRepository;
import com.ga.gatekeeper.repository.RolePermissionRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Set;

@Component
public class RolePermissionSeeder implements Seeder {

    private static final Logger log = LoggerFactory.getLogger(RolePermissionSeeder.class);

    private static final Set<String> PLATFORM_ADMIN_PERMISSIONS = Set.of(
            PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW,
            PermissionCodes.PLATFORM_ORGANIZATIONS_SUSPEND,
            PermissionCodes.PLATFORM_USERS_VIEW,
            PermissionCodes.PLATFORM_USERS_SUSPEND,
            PermissionCodes.PLATFORM_ROLES_VIEW,
            PermissionCodes.PLATFORM_ROLES_MANAGE,
            PermissionCodes.PLATFORM_LOGS_VIEW,
            PermissionCodes.PLATFORM_ANALYTICS_VIEW,
            PermissionCodes.PLATFORM_SUPPORT_INSPECT
    );

    private static final Set<String> PLATFORM_STAFF_PERMISSIONS = Set.of(
            PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW,
            PermissionCodes.PLATFORM_USERS_VIEW,
            PermissionCodes.PLATFORM_LOGS_VIEW,
            PermissionCodes.PLATFORM_ANALYTICS_VIEW,
            PermissionCodes.PLATFORM_SUPPORT_INSPECT
    );

    private static final Set<String> ORG_OWNER_PERMISSIONS = Set.of(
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
    );

    private static final Set<String> ORG_DEVELOPER_PERMISSIONS = Set.of(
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
    );

    private static final Set<String> ORG_VIEWER_PERMISSIONS = Set.of(
            PermissionCodes.ORG_SETTINGS_VIEW,
            PermissionCodes.ORG_SERVICES_VIEW,
            PermissionCodes.ORG_ROUTE_RULES_VIEW,
            PermissionCodes.ORG_API_CONSUMERS_VIEW,
            PermissionCodes.ORG_API_KEYS_VIEW,
            PermissionCodes.ORG_RATE_LIMITS_VIEW,
            PermissionCodes.ORG_USAGE_LOGS_VIEW,
            PermissionCodes.ORG_ANALYTICS_VIEW
    );

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;

    public RolePermissionSeeder(
            RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            RolePermissionRepository rolePermissionRepository
    ) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
    }

    @Override
    public void seed() {
        log.info("RolePermissionSeeder: starting");

        int assigned = 0;
        assigned += seedRolePermissions(PlatformRoleSeeder.PLATFORM_ADMIN_CODE, PLATFORM_ADMIN_PERMISSIONS);
        assigned += seedRolePermissions(PlatformRoleSeeder.PLATFORM_STAFF_CODE, PLATFORM_STAFF_PERMISSIONS);
        assigned += seedRolePermissions(OrganizationRoleSeeder.ORG_OWNER_CODE, ORG_OWNER_PERMISSIONS);
        assigned += seedRolePermissions(OrganizationRoleSeeder.ORG_DEVELOPER_CODE, ORG_DEVELOPER_PERMISSIONS);
        assigned += seedRolePermissions(OrganizationRoleSeeder.ORG_VIEWER_CODE, ORG_VIEWER_PERMISSIONS);

        if (assigned == 0) {
            log.info("RolePermissionSeeder: skipped, already seeded");
        } else {
            log.info("RolePermissionSeeder: finished");
        }
    }

    private int seedRolePermissions(String roleCode, Set<String> permissionCodes) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new IllegalStateException("Missing role: " + roleCode));

        int assigned = 0;
        for (String permissionCode : permissionCodes) {
            Permission permission = permissionRepository.findByCode(permissionCode)
                    .orElseThrow(() -> new IllegalStateException("Missing permission: " + permissionCode));
            if (assignPermission(role, permission)) {
                assigned++;
            }
        }
        return assigned;
    }

    private boolean assignPermission(Role role, Permission permission) {
        validateScopeMatch(role, permission);

        if (rolePermissionRepository.existsByRoleIdAndPermissionId(role.getId(), permission.getId())) {
            return false;
        }

        RolePermissionId id = new RolePermissionId();
        id.setRoleId(role.getId());
        id.setPermissionId(permission.getId());

        RolePermission rolePermission = new RolePermission();
        rolePermission.setId(id);
        rolePermission.setRole(role);
        rolePermission.setPermission(permission);
        rolePermissionRepository.save(rolePermission);
        return true;
    }

    static void validateScopeMatch(Role role, Permission permission) {
        if (role.getScopeType() != permission.getScopeType()) {
            throw new IllegalStateException(
                    "Scope type mismatch for role " + role.getCode()
                            + " and permission " + permission.getCode()
            );
        }

        ScopeType expectedScope = resolveScopeTypeFromCode(permission.getCode());
        if (permission.getScopeType() != expectedScope) {
            throw new IllegalStateException(
                    "Permission code prefix does not match scope type: " + permission.getCode()
            );
        }
    }

    private static ScopeType resolveScopeTypeFromCode(String code) {
        if (code.startsWith("platform.")) {
            return ScopeType.PLATFORM;
        }
        if (code.startsWith("org.")) {
            return ScopeType.ORGANIZATION;
        }
        throw new IllegalStateException("Unrecognized permission code prefix: " + code);
    }
}
