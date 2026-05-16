package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.Permission;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.ScopeType;
import com.ga.gatekeeper.repository.PermissionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PermissionSeeder implements Seeder {

    private static final Logger log = LoggerFactory.getLogger(PermissionSeeder.class);

    private record PermissionDefinition(String code, String description, String category, ScopeType scopeType) {
    }

    private static final List<PermissionDefinition> PERMISSIONS = List.of(
            new PermissionDefinition(
                    PermissionCodes.PLATFORM_ORGANIZATIONS_VIEW,
                    "View all tenant organizations.",
                    "Organizations",
                    ScopeType.PLATFORM
            ),
            new PermissionDefinition(
                    PermissionCodes.PLATFORM_ORGANIZATIONS_SUSPEND,
                    "Suspend or reactivate tenant organizations.",
                    "Organizations",
                    ScopeType.PLATFORM
            ),
            new PermissionDefinition(
                    PermissionCodes.PLATFORM_USERS_VIEW,
                    "View platform users.",
                    "Users",
                    ScopeType.PLATFORM
            ),
            new PermissionDefinition(
                    PermissionCodes.PLATFORM_USERS_SUSPEND,
                    "Suspend or reactivate platform users.",
                    "Users",
                    ScopeType.PLATFORM
            ),
            new PermissionDefinition(
                    PermissionCodes.PLATFORM_ROLES_VIEW,
                    "View platform roles and assignments.",
                    "RBAC",
                    ScopeType.PLATFORM
            ),
            new PermissionDefinition(
                    PermissionCodes.PLATFORM_ROLES_MANAGE,
                    "Assign or remove platform roles.",
                    "RBAC",
                    ScopeType.PLATFORM
            ),
            new PermissionDefinition(
                    PermissionCodes.PLATFORM_LOGS_VIEW,
                    "View global usage and gateway logs derived from tenant usage logs.",
                    "Logs",
                    ScopeType.PLATFORM
            ),
            new PermissionDefinition(
                    PermissionCodes.PLATFORM_ANALYTICS_VIEW,
                    "View global system analytics derived from tenant usage logs.",
                    "Analytics",
                    ScopeType.PLATFORM
            ),
            new PermissionDefinition(
                    PermissionCodes.PLATFORM_SUPPORT_INSPECT,
                    "Inspect tenant records and masked metadata for debugging/support.",
                    "Support",
                    ScopeType.PLATFORM
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_SETTINGS_VIEW,
                    "View organization settings.",
                    "Organization",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_SETTINGS_UPDATE,
                    "Update organization settings.",
                    "Organization",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_MEMBERS_VIEW,
                    "View organization members.",
                    "Members",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_MEMBERS_INVITE,
                    "Invite or add users to the organization.",
                    "Members",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_MEMBERS_REMOVE,
                    "Remove users from the organization.",
                    "Members",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_MEMBERS_ROLES_ASSIGN,
                    "Assign organization roles to members.",
                    "Members/RBAC",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_SERVICES_VIEW,
                    "View registered API services.",
                    "API Services",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_SERVICES_CREATE,
                    "Register a new API service.",
                    "API Services",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_SERVICES_UPDATE,
                    "Update API service configuration.",
                    "API Services",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_SERVICES_DEACTIVATE,
                    "Deactivate API services.",
                    "API Services",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_ROUTE_RULES_VIEW,
                    "View route rules.",
                    "Route Rules",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_ROUTE_RULES_CREATE,
                    "Create route rules.",
                    "Route Rules",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_ROUTE_RULES_UPDATE,
                    "Update route rules.",
                    "Route Rules",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_ROUTE_RULES_DEACTIVATE,
                    "Deactivate route rules.",
                    "Route Rules",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_API_CONSUMERS_VIEW,
                    "View API consumers.",
                    "API Consumers",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_API_CONSUMERS_CREATE,
                    "Create API consumers.",
                    "API Consumers",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_API_CONSUMERS_UPDATE,
                    "Update API consumers.",
                    "API Consumers",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_API_CONSUMERS_DEACTIVATE,
                    "Deactivate API consumers.",
                    "API Consumers",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_API_KEYS_VIEW,
                    "View masked API key metadata.",
                    "API Keys",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_API_KEYS_CREATE,
                    "Create API keys.",
                    "API Keys",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_API_KEYS_REVOKE,
                    "Revoke or deactivate API keys.",
                    "API Keys",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_API_KEYS_SCOPES_MANAGE,
                    "Configure API key scopes.",
                    "API Keys",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_RATE_LIMITS_VIEW,
                    "View rate limit policies.",
                    "Rate Limits",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_RATE_LIMITS_MANAGE,
                    "Create or update rate limit policies.",
                    "Rate Limits",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_USAGE_LOGS_VIEW,
                    "View organization usage logs.",
                    "Logs",
                    ScopeType.ORGANIZATION
            ),
            new PermissionDefinition(
                    PermissionCodes.ORG_ANALYTICS_VIEW,
                    "View organization analytics.",
                    "Analytics",
                    ScopeType.ORGANIZATION
            )
    );

    private final PermissionRepository permissionRepository;

    public PermissionSeeder(PermissionRepository permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    @Override
    public void seed() {
        log.info("PermissionSeeder: starting");

        int changed = 0;
        for (PermissionDefinition definition : PERMISSIONS) {
            if (upsertPermission(definition)) {
                changed++;
            }
        }

        if (changed == 0) {
            log.info("PermissionSeeder: skipped, already seeded");
        } else {
            log.info("PermissionSeeder: finished");
        }
    }

    private boolean upsertPermission(PermissionDefinition definition) {
        return permissionRepository.findByCode(definition.code())
                .map(existing -> updateIfChanged(existing, definition))
                .orElseGet(() -> {
                    permissionRepository.save(toPermission(definition));
                    return true;
                });
    }

    private boolean updateIfChanged(Permission existing, PermissionDefinition definition) {
        boolean changed = false;
        if (!existing.getDescription().equals(definition.description())) {
            existing.setDescription(definition.description());
            changed = true;
        }
        if (!existing.getCategory().equals(definition.category())) {
            existing.setCategory(definition.category());
            changed = true;
        }
        if (existing.getScopeType() != definition.scopeType()) {
            existing.setScopeType(definition.scopeType());
            changed = true;
        }
        if (changed) {
            permissionRepository.save(existing);
        }
        return changed;
    }

    private Permission toPermission(PermissionDefinition definition) {
        Permission permission = new Permission();
        permission.setCode(definition.code());
        permission.setDescription(definition.description());
        permission.setCategory(definition.category());
        permission.setScopeType(definition.scopeType());
        return permission;
    }
}
