package com.ga.gatekeeper.model;

public final class OrgPermissionCodes {

    public static final String SERVICES_CREATE = "org.services.create";
    public static final String SERVICES_VIEW = "org.services.view";
    public static final String SERVICES_UPDATE = "org.services.update";
    public static final String SERVICES_DELETE = "org.services.delete";

    public static final String ROUTE_RULES_CREATE = "org.route_rules.create";
    public static final String ROUTE_RULES_VIEW = "org.route_rules.view";
    public static final String ROUTE_RULES_UPDATE = "org.route_rules.update";
    public static final String ROUTE_RULES_DELETE = "org.route_rules.delete";

    public static final String API_KEYS_CREATE = "org.api_keys.create";
    public static final String API_KEYS_VIEW = "org.api_keys.view";
    public static final String API_KEYS_UPDATE = "org.api_keys.update";
    public static final String API_KEYS_DELETE = "org.api_keys.delete";

    private OrgPermissionCodes() {
    }
}
