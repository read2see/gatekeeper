package com.ga.gatekeeper.model;

public final class PermissionCodes {

    // Platform permissions
    public static final String PLATFORM_ORGANIZATIONS_VIEW = "platform.organizations.view";
    public static final String PLATFORM_ORGANIZATIONS_SUSPEND = "platform.organizations.suspend";
    public static final String PLATFORM_USERS_VIEW = "platform.users.view";
    public static final String PLATFORM_USERS_SUSPEND = "platform.users.suspend";
    public static final String PLATFORM_ROLES_VIEW = "platform.roles.view";
    public static final String PLATFORM_ROLES_MANAGE = "platform.roles.manage";
    public static final String PLATFORM_LOGS_VIEW = "platform.logs.view";
    public static final String PLATFORM_ANALYTICS_VIEW = "platform.analytics.view";
    public static final String PLATFORM_SUPPORT_INSPECT = "platform.support.inspect";
    public static final String PLATFORM_AUDIT_VIEW = "platform.audit.view";

    // Organization permissions
    public static final String ORG_SETTINGS_VIEW = "org.settings.view";
    public static final String ORG_SETTINGS_UPDATE = "org.settings.update";
    public static final String ORG_MEMBERS_VIEW = "org.members.view";
    public static final String ORG_MEMBERS_INVITE = "org.members.invite";
    public static final String ORG_MEMBERS_REMOVE = "org.members.remove";
    public static final String ORG_MEMBERS_ROLES_ASSIGN = "org.members.roles.assign";
    public static final String ORG_SERVICES_VIEW = "org.services.view";
    public static final String ORG_SERVICES_CREATE = "org.services.create";
    public static final String ORG_SERVICES_UPDATE = "org.services.update";
    public static final String ORG_SERVICES_DEACTIVATE = "org.services.deactivate";
    public static final String ORG_ROUTE_RULES_VIEW = "org.route_rules.view";
    public static final String ORG_ROUTE_RULES_CREATE = "org.route_rules.create";
    public static final String ORG_ROUTE_RULES_UPDATE = "org.route_rules.update";
    public static final String ORG_ROUTE_RULES_DEACTIVATE = "org.route_rules.deactivate";
    public static final String ORG_API_CONSUMERS_VIEW = "org.api_consumers.view";
    public static final String ORG_API_CONSUMERS_CREATE = "org.api_consumers.create";
    public static final String ORG_API_CONSUMERS_UPDATE = "org.api_consumers.update";
    public static final String ORG_API_CONSUMERS_DEACTIVATE = "org.api_consumers.deactivate";
    public static final String ORG_API_KEYS_VIEW = "org.api_keys.view";
    public static final String ORG_API_KEYS_CREATE = "org.api_keys.create";
    public static final String ORG_API_KEYS_REVOKE = "org.api_keys.revoke";
    public static final String ORG_API_KEYS_SCOPES_MANAGE = "org.api_keys.scopes.manage";
    public static final String ORG_API_KEYS_ROTATE = "org.api_keys.rotate";
    public static final String ORG_RATE_LIMITS_VIEW = "org.rate_limits.view";
    public static final String ORG_RATE_LIMITS_MANAGE = "org.rate_limits.manage";
    public static final String ORG_USAGE_LOGS_VIEW = "org.usage_logs.view";
    public static final String ORG_ANALYTICS_VIEW = "org.analytics.view";

    private PermissionCodes() {
    }
}
