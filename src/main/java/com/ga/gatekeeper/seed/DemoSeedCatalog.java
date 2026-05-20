package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiConsumerType;
import com.ga.gatekeeper.model.ApiKeyStatus;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.OrganizationStatus;
import com.ga.gatekeeper.model.RateLimitWindowUnit;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Stable demo definitions for {@link DemoSeeder}. Natural keys (emails, slugs, names) are fixed so
 * re-runs remain idempotent and dev credentials stay predictable.
 */
public final class DemoSeedCatalog {

    public static final String DEMO_PASSWORD = "Demo@12345";
    public static final String PRIMARY_MARKER_EMAIL = "sarah.owner@gatekeeper.demo";
    public static final String KEY_PREFIX = "gk_live_";
    public static final String USAGE_LOG_REQUEST_ID_PREFIX = "demo-seed:";
    public static final String PAYMENTS_INTERNAL_AUTH_HEADER = "X-Internal-Token";
    public static final String PAYMENTS_INTERNAL_SECRET_PLAINTEXT = "demo-acme-payments-internal-secret";

    private DemoSeedCatalog() {
    }

    public static List<DemoUserDef> users() {
        return USERS;
    }

    public static Optional<DemoUserDef> userByEmail(String email) {
        return USERS.stream()
                .filter(user -> user.email().equals(email))
                .findFirst();
    }

    public static List<DemoOrganizationDef> organizations() {
        return ORGANIZATIONS;
    }

    public static Optional<DemoOrganizationDef> organizationBySlug(String slug) {
        return ORGANIZATIONS.stream()
                .filter(org -> org.slug().equals(slug))
                .findFirst();
    }

    public static List<DemoMembershipDef> memberships() {
        return MEMBERSHIPS;
    }

    public static List<DemoMembershipDef> membershipsForOrg(String orgSlug) {
        return MEMBERSHIPS.stream()
                .filter(membership -> membership.orgSlug().equals(orgSlug))
                .toList();
    }

    public static List<DemoServiceDef> services() {
        return SERVICES;
    }

    public static List<DemoServiceDef> servicesForOrg(String orgSlug) {
        return SERVICES.stream()
                .filter(service -> service.orgSlug().equals(orgSlug))
                .toList();
    }

    public static Optional<DemoServiceDef> serviceByOrgAndSlug(String orgSlug, String serviceSlug) {
        return SERVICES.stream()
                .filter(service -> service.orgSlug().equals(orgSlug) && service.slug().equals(serviceSlug))
                .findFirst();
    }

    public static List<DemoRouteDef> routes() {
        return ROUTES;
    }

    public static List<DemoRouteDef> routesForService(String orgSlug, String serviceSlug) {
        return ROUTES.stream()
                .filter(route -> route.orgSlug().equals(orgSlug) && route.serviceSlug().equals(serviceSlug))
                .toList();
    }

    public static List<DemoConsumerDef> consumers() {
        return CONSUMERS;
    }

    public static List<DemoConsumerDef> consumersForOrg(String orgSlug) {
        return CONSUMERS.stream()
                .filter(consumer -> consumer.orgSlug().equals(orgSlug))
                .toList();
    }

    public static List<DemoApiKeyDef> apiKeys() {
        return API_KEYS;
    }

    public static List<DemoApiKeyDef> apiKeysForOrg(String orgSlug) {
        return API_KEYS.stream()
                .filter(key -> key.orgSlug().equals(orgSlug))
                .toList();
    }

    public record DemoUserDef(
            String email,
            String fullName,
            boolean active,
            boolean emailVerified,
            String platformRoleCode
    ) {
        public boolean hasPlatformRole() {
            return platformRoleCode != null && !platformRoleCode.isBlank();
        }
    }

    public record DemoOrganizationDef(
            String name,
            String slug,
            OrganizationStatus status
    ) {
    }

    public record DemoMembershipDef(
            String orgSlug,
            String userEmail,
            String roleCode,
            MembershipStatus status
    ) {
        public DemoMembershipDef(String orgSlug, String userEmail, String roleCode) {
            this(orgSlug, userEmail, roleCode, MembershipStatus.ACTIVE);
        }
    }

    public record DemoServiceDef(
            String orgSlug,
            String slug,
            String name,
            String baseUrl,
            ApiServiceStatus status,
            String internalAuthHeaderName,
            String internalSecretPlaintext
    ) {
        public DemoServiceDef(
                String orgSlug,
                String slug,
                String name,
                String baseUrl,
                ApiServiceStatus status
        ) {
            this(orgSlug, slug, name, baseUrl, status, null, null);
        }

        public boolean hasInternalAuth() {
            return internalAuthHeaderName != null && internalSecretPlaintext != null;
        }
    }

    public record DemoRouteDef(
            String orgSlug,
            String serviceSlug,
            HttpMethod method,
            String pathPattern,
            String requiredScope
    ) {
    }

    public record DemoConsumerDef(
            String orgSlug,
            String name,
            ApiConsumerType type,
            ApiConsumerStatus status
    ) {
    }

    public record DemoRateLimitPolicyDef(
            int requestLimit,
            RateLimitWindowUnit windowUnit,
            int windowSize,
            boolean active
    ) {
    }

    public record DemoApiKeyDef(
            String orgSlug,
            String serviceSlug,
            String name,
            String keySlug,
            String rawKey,
            ApiKeyStatus status,
            Set<String> scopes,
            String consumerName,
            Integer expiresDaysAgo,
            DemoRateLimitPolicyDef rateLimitPolicy
    ) {
        public String scopesCsv() {
            return String.join(",", scopes);
        }

        public String logReference() {
            return orgSlug + "/" + serviceSlug + "/" + keySlug + ": " + rawKey;
        }
    }

    private static final List<DemoUserDef> USERS = List.of(
            new DemoUserDef("sarah.owner@gatekeeper.demo", "Sarah Chen", true, true, null),
            new DemoUserDef("omar.owner@gatekeeper.demo", "Omar Hassan", true, true, null),
            new DemoUserDef("lina.dev@gatekeeper.demo", "Lina Park", true, true, null),
            new DemoUserDef("noah.viewer@gatekeeper.demo", "Noah Brooks", true, true, null),
            new DemoUserDef("mira.unverified@gatekeeper.demo", "Mira Ali", true, false, null),
            new DemoUserDef("yousef.inactive@gatekeeper.demo", "Yousef Rahman", false, true, null),
            new DemoUserDef("support@gatekeeper.demo", "Demo Support", true, true, PlatformRoleSeeder.PLATFORM_STAFF_CODE),
            new DemoUserDef("analyst@gatekeeper.demo", "Demo Analyst", true, true, PlatformRoleSeeder.PLATFORM_STAFF_CODE)
    );

    private static final List<DemoOrganizationDef> ORGANIZATIONS = List.of(
            new DemoOrganizationDef("Acme Fintech", "acme-fintech", OrganizationStatus.ACTIVE),
            new DemoOrganizationDef("HealthBridge", "health-bridge", OrganizationStatus.ACTIVE),
            new DemoOrganizationDef("RetailPilot", "retail-pilot", OrganizationStatus.ACTIVE),
            new DemoOrganizationDef("EduCloud", "edu-cloud", OrganizationStatus.SUSPENDED),
            new DemoOrganizationDef("LogiTrack", "logi-track", OrganizationStatus.ACTIVE)
    );

    private static final List<DemoMembershipDef> MEMBERSHIPS = List.of(
            new DemoMembershipDef("acme-fintech", "sarah.owner@gatekeeper.demo", OrganizationRoleSeeder.ORG_OWNER_CODE),
            new DemoMembershipDef("acme-fintech", "lina.dev@gatekeeper.demo", OrganizationRoleSeeder.ORG_DEVELOPER_CODE),
            new DemoMembershipDef("acme-fintech", "noah.viewer@gatekeeper.demo", OrganizationRoleSeeder.ORG_VIEWER_CODE),
            new DemoMembershipDef("health-bridge", "omar.owner@gatekeeper.demo", OrganizationRoleSeeder.ORG_OWNER_CODE),
            new DemoMembershipDef("health-bridge", "lina.dev@gatekeeper.demo", OrganizationRoleSeeder.ORG_DEVELOPER_CODE),
            new DemoMembershipDef("retail-pilot", "sarah.owner@gatekeeper.demo", OrganizationRoleSeeder.ORG_OWNER_CODE),
            new DemoMembershipDef(
                    "edu-cloud",
                    "noah.viewer@gatekeeper.demo",
                    OrganizationRoleSeeder.ORG_VIEWER_CODE,
                    MembershipStatus.SUSPENDED
            ),
            new DemoMembershipDef(
                    "edu-cloud",
                    "yousef.inactive@gatekeeper.demo",
                    OrganizationRoleSeeder.ORG_DEVELOPER_CODE,
                    MembershipStatus.SUSPENDED
            ),
            new DemoMembershipDef("logi-track", "omar.owner@gatekeeper.demo", OrganizationRoleSeeder.ORG_OWNER_CODE)
    );

    private static final List<DemoServiceDef> SERVICES = List.of(
            new DemoServiceDef(
                    "acme-fintech",
                    "payments",
                    "Payments API",
                    "https://api.acme-fintech.demo",
                    ApiServiceStatus.ACTIVE,
                    PAYMENTS_INTERNAL_AUTH_HEADER,
                    PAYMENTS_INTERNAL_SECRET_PLAINTEXT
            ),
            new DemoServiceDef(
                    "acme-fintech",
                    "accounts",
                    "Accounts API",
                    "https://api.acme-fintech.demo",
                    ApiServiceStatus.ACTIVE
            ),
            new DemoServiceDef(
                    "acme-fintech",
                    "fraud-scoring",
                    "Fraud Scoring API",
                    "https://api.acme-fintech.demo",
                    ApiServiceStatus.ACTIVE
            ),
            new DemoServiceDef(
                    "health-bridge",
                    "patient-records",
                    "Patient Records API",
                    "https://api.healthbridge.demo",
                    ApiServiceStatus.ACTIVE
            ),
            new DemoServiceDef(
                    "health-bridge",
                    "appointments",
                    "Appointment API",
                    "https://api.healthbridge.demo",
                    ApiServiceStatus.ACTIVE
            ),
            new DemoServiceDef(
                    "retail-pilot",
                    "inventory",
                    "Inventory API",
                    "https://api.retailpilot.demo",
                    ApiServiceStatus.ACTIVE
            ),
            new DemoServiceDef(
                    "retail-pilot",
                    "orders",
                    "Orders API",
                    "https://api.retailpilot.demo",
                    ApiServiceStatus.ACTIVE
            ),
            new DemoServiceDef(
                    "logi-track",
                    "shipments",
                    "Shipment Tracking API",
                    "https://api.logitrack.demo",
                    ApiServiceStatus.ACTIVE
            ),
            new DemoServiceDef(
                    "logi-track",
                    "fleet-telemetry",
                    "Fleet Telemetry API",
                    "https://api.logitrack.demo",
                    ApiServiceStatus.ACTIVE
            ),
            new DemoServiceDef(
                    "edu-cloud",
                    "courses",
                    "Courses API",
                    "https://api.educloud.demo",
                    ApiServiceStatus.ARCHIVED
            )
    );

    private static final List<DemoRouteDef> ROUTES = List.of(
            new DemoRouteDef("acme-fintech", "payments", HttpMethod.GET, "/v1/payments/**", "payments.read"),
            new DemoRouteDef("acme-fintech", "payments", HttpMethod.POST, "/v1/payments", "payments.write"),
            new DemoRouteDef("acme-fintech", "accounts", HttpMethod.GET, "/v1/accounts/**", "accounts.read"),
            new DemoRouteDef(
                    "acme-fintech",
                    "fraud-scoring",
                    HttpMethod.POST,
                    "/v1/fraud-scoring/analyze",
                    "fraud.analyze"
            ),
            new DemoRouteDef(
                    "health-bridge",
                    "patient-records",
                    HttpMethod.GET,
                    "/v1/patients/**",
                    "patients.read"
            ),
            new DemoRouteDef(
                    "health-bridge",
                    "appointments",
                    HttpMethod.POST,
                    "/v1/appointments",
                    "appointments.write"
            ),
            new DemoRouteDef(
                    "health-bridge",
                    "appointments",
                    HttpMethod.GET,
                    "/v1/appointments/**",
                    "appointments.read"
            ),
            new DemoRouteDef("retail-pilot", "inventory", HttpMethod.GET, "/v1/inventory/**", "inventory.read"),
            new DemoRouteDef("retail-pilot", "orders", HttpMethod.POST, "/v1/orders", "orders.write"),
            new DemoRouteDef("logi-track", "shipments", HttpMethod.GET, "/v1/shipments/**", "shipments.read"),
            new DemoRouteDef(
                    "logi-track",
                    "fleet-telemetry",
                    HttpMethod.GET,
                    "/v1/telemetry/**",
                    "telemetry.read"
            ),
            new DemoRouteDef("edu-cloud", "courses", HttpMethod.GET, "/v1/courses/**", "courses.read")
    );

    private static final List<DemoConsumerDef> CONSUMERS = List.of(
            new DemoConsumerDef("acme-fintech", "Mobile App", ApiConsumerType.EXTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("acme-fintech", "Partner Portal", ApiConsumerType.PARTNER, ApiConsumerStatus.SUSPENDED),
            new DemoConsumerDef("acme-fintech", "Internal Dashboard", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("acme-fintech", "Batch Worker", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("acme-fintech", "Analytics Pipeline", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("health-bridge", "Mobile App", ApiConsumerType.EXTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("health-bridge", "Partner Portal", ApiConsumerType.PARTNER, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("health-bridge", "Internal Dashboard", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("health-bridge", "Batch Worker", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("health-bridge", "Analytics Pipeline", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("retail-pilot", "Mobile App", ApiConsumerType.EXTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("retail-pilot", "Partner Portal", ApiConsumerType.PARTNER, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("retail-pilot", "Internal Dashboard", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("retail-pilot", "Batch Worker", ApiConsumerType.INTERNAL, ApiConsumerStatus.ARCHIVED),
            new DemoConsumerDef("retail-pilot", "Analytics Pipeline", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("logi-track", "Mobile App", ApiConsumerType.EXTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("logi-track", "Partner Portal", ApiConsumerType.PARTNER, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("logi-track", "Internal Dashboard", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("logi-track", "Batch Worker", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("logi-track", "Analytics Pipeline", ApiConsumerType.INTERNAL, ApiConsumerStatus.ACTIVE),
            new DemoConsumerDef("edu-cloud", "Mobile App", ApiConsumerType.EXTERNAL, ApiConsumerStatus.ARCHIVED),
            new DemoConsumerDef("edu-cloud", "Partner Portal", ApiConsumerType.PARTNER, ApiConsumerStatus.ARCHIVED),
            new DemoConsumerDef("edu-cloud", "Internal Dashboard", ApiConsumerType.INTERNAL, ApiConsumerStatus.ARCHIVED),
            new DemoConsumerDef("edu-cloud", "Batch Worker", ApiConsumerType.INTERNAL, ApiConsumerStatus.ARCHIVED),
            new DemoConsumerDef("edu-cloud", "Analytics Pipeline", ApiConsumerType.INTERNAL, ApiConsumerStatus.ARCHIVED)
    );

    private static final List<DemoApiKeyDef> API_KEYS = List.of(
            new DemoApiKeyDef(
                    "acme-fintech",
                    "payments",
                    "Acme Mobile Read",
                    "mobile-read",
                    KEY_PREFIX + "acme1",
                    ApiKeyStatus.ACTIVE,
                    Set.of("payments.read", "accounts.read"),
                    "Mobile App",
                    null,
                    new DemoRateLimitPolicyDef(5, RateLimitWindowUnit.MINUTES, 1, true)
            ),
            new DemoApiKeyDef(
                    "acme-fintech",
                    "payments",
                    "Acme Mobile Write",
                    "mobile-write",
                    KEY_PREFIX + "acme2",
                    ApiKeyStatus.ACTIVE,
                    Set.of("payments.read", "payments.write"),
                    "Mobile App",
                    null,
                    new DemoRateLimitPolicyDef(1000, RateLimitWindowUnit.DAYS, 1, true)
            ),
            new DemoApiKeyDef(
                    "acme-fintech",
                    "payments",
                    "Acme Revoked Partner",
                    "revoked-partner",
                    KEY_PREFIX + "acme3",
                    ApiKeyStatus.REVOKED,
                    Set.of("payments.read"),
                    "Partner Portal",
                    null,
                    null
            ),
            new DemoApiKeyDef(
                    "acme-fintech",
                    "accounts",
                    "Acme Expired Internal",
                    "expired-internal",
                    KEY_PREFIX + "acme4",
                    ApiKeyStatus.ACTIVE,
                    Set.of("accounts.read"),
                    "Internal Dashboard",
                    30,
                    null
            ),
            new DemoApiKeyDef(
                    "health-bridge",
                    "patient-records",
                    "HealthBridge Clinical",
                    "clinical",
                    KEY_PREFIX + "hlth1",
                    ApiKeyStatus.ACTIVE,
                    Set.of("patients.read", "appointments.write"),
                    "Internal Dashboard",
                    null,
                    new DemoRateLimitPolicyDef(100, RateLimitWindowUnit.HOURS, 1, false)
            ),
            new DemoApiKeyDef(
                    "retail-pilot",
                    "orders",
                    "RetailPilot Spike Key",
                    "spike",
                    KEY_PREFIX + "rtlp1",
                    ApiKeyStatus.ACTIVE,
                    Set.of("orders.write", "inventory.read"),
                    "Mobile App",
                    null,
                    null
            ),
            new DemoApiKeyDef(
                    "logi-track",
                    "fleet-telemetry",
                    "LogiTrack Telemetry",
                    "telemetry",
                    KEY_PREFIX + "logi1",
                    ApiKeyStatus.ACTIVE,
                    Set.of("telemetry.read", "shipments.read"),
                    "Analytics Pipeline",
                    null,
                    null
            ),
            new DemoApiKeyDef(
                    "edu-cloud",
                    "courses",
                    "EduCloud Legacy",
                    "legacy",
                    KEY_PREFIX + "educ1",
                    ApiKeyStatus.ACTIVE,
                    Set.of("courses.read"),
                    "Mobile App",
                    null,
                    null
            )
    );
}
