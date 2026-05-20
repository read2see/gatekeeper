package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiRateLimitPolicy;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.Role;
import com.ga.gatekeeper.model.RouteRule;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.model.UserPlatformRole;
import com.ga.gatekeeper.repository.ApiConsumerRepository;
import com.ga.gatekeeper.repository.ApiKeyRepository;
import com.ga.gatekeeper.repository.ApiRateLimitPolicyRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RoleRepository;
import com.ga.gatekeeper.repository.RouteRuleRepository;
import com.ga.gatekeeper.repository.UserPlatformRoleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.service.RoleAssignmentValidator;
import com.ga.gatekeeper.service.SecretEncryptionService;
import com.ga.gatekeeper.specification.ApiConsumerSpecification;
import com.ga.gatekeeper.specification.ApiKeySpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
public class DemoSeeder implements Seeder {

    private static final Logger log = LoggerFactory.getLogger(DemoSeeder.class);
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();
    private static final int LOOKUP_PREFIX_LENGTH = 12;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserPlatformRoleRepository userPlatformRoleRepository;
    private final RoleAssignmentValidator roleAssignmentValidator;
    private final OrganizationRepository organizationRepository;
    private final MembershipRepository membershipRepository;
    private final ApiServiceRepository apiServiceRepository;
    private final RouteRuleRepository routeRuleRepository;
    private final ApiConsumerRepository apiConsumerRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final ApiRateLimitPolicyRepository apiRateLimitPolicyRepository;
    private final DemoUsageLogGenerator demoUsageLogGenerator;
    private final PasswordEncoder passwordEncoder;
    private final SecretEncryptionService secretEncryptionService;
    private final String activeProfiles;
    private final boolean demoSeedEnabled;

    public DemoSeeder(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserPlatformRoleRepository userPlatformRoleRepository,
            RoleAssignmentValidator roleAssignmentValidator,
            OrganizationRepository organizationRepository,
            MembershipRepository membershipRepository,
            ApiServiceRepository apiServiceRepository,
            RouteRuleRepository routeRuleRepository,
            ApiConsumerRepository apiConsumerRepository,
            ApiKeyRepository apiKeyRepository,
            ApiRateLimitPolicyRepository apiRateLimitPolicyRepository,
            DemoUsageLogGenerator demoUsageLogGenerator,
            PasswordEncoder passwordEncoder,
            SecretEncryptionService secretEncryptionService,
            @Value("${spring.profiles.active:}") String activeProfiles,
            @Value("${app.demo-seed.enabled:false}") boolean demoSeedEnabled
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userPlatformRoleRepository = userPlatformRoleRepository;
        this.roleAssignmentValidator = roleAssignmentValidator;
        this.organizationRepository = organizationRepository;
        this.membershipRepository = membershipRepository;
        this.apiServiceRepository = apiServiceRepository;
        this.routeRuleRepository = routeRuleRepository;
        this.apiConsumerRepository = apiConsumerRepository;
        this.apiKeyRepository = apiKeyRepository;
        this.apiRateLimitPolicyRepository = apiRateLimitPolicyRepository;
        this.demoUsageLogGenerator = demoUsageLogGenerator;
        this.passwordEncoder = passwordEncoder;
        this.secretEncryptionService = secretEncryptionService;
        this.activeProfiles = activeProfiles;
        this.demoSeedEnabled = demoSeedEnabled;
    }

    @Override
    public void seed() {
        if (!activeProfiles.contains("dev")) {
            log.info("DemoSeeder: skipped, not dev profile");
            return;
        }
        if (!demoSeedEnabled) {
            log.info("DemoSeeder: skipped, app.demo-seed.enabled=false");
            return;
        }

        if (userRepository.findByEmail(DemoSeedCatalog.PRIMARY_MARKER_EMAIL).isPresent()) {
            log.info("DemoSeeder: skipped, already seeded");
            return;
        }

        log.info("DemoSeeder: starting");

        Map<String, User> usersByEmail = seedUsers();
        User demoCreator = usersByEmail.get(DemoSeedCatalog.PRIMARY_MARKER_EMAIL);
        Map<String, Organization> organizationsBySlug = seedOrganizations();
        seedMemberships(usersByEmail, organizationsBySlug);
        Map<String, ApiService> servicesByKey = seedServices(organizationsBySlug);
        seedRoutes(servicesByKey);
        Map<String, ApiConsumer> consumersByKey = seedConsumers(organizationsBySlug);
        seedApiKeys(organizationsBySlug, servicesByKey, consumersByKey, demoCreator);
        demoUsageLogGenerator.generateIfAbsent();

        logDemoCredentialsAndKeys();
        log.info("DemoSeeder: finished");
    }

    private Map<String, User> seedUsers() {
        Map<String, User> usersByEmail = new HashMap<>();
        String encodedPassword = passwordEncoder.encode(DemoSeedCatalog.DEMO_PASSWORD);

        for (DemoSeedCatalog.DemoUserDef userDef : DemoSeedCatalog.users()) {
            User user = userRepository.findByEmail(userDef.email())
                    .orElseGet(() -> {
                        User created = new User();
                        created.setEmail(userDef.email());
                        created.setPassword(encodedPassword);
                        created.setFullName(userDef.fullName());
                        created.setActive(userDef.active());
                        created.setEmailVerified(userDef.emailVerified());
                        return userRepository.save(created);
                    });
            usersByEmail.put(userDef.email(), user);

            if (userDef.hasPlatformRole()) {
                assignPlatformRole(user, userDef.platformRoleCode());
            }
        }

        return usersByEmail;
    }

    private void assignPlatformRole(User user, String roleCode) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseThrow(() -> new IllegalStateException("Missing platform role: " + roleCode));
        roleAssignmentValidator.validatePlatformRole(role);

        if (userPlatformRoleRepository.existsByUserIdAndRoleId(user.getId(), role.getId())) {
            return;
        }

        UserPlatformRole assignment = new UserPlatformRole();
        assignment.setUser(user);
        assignment.setRole(role);
        userPlatformRoleRepository.save(assignment);
    }

    private Map<String, Organization> seedOrganizations() {
        Map<String, Organization> organizationsBySlug = new HashMap<>();

        for (DemoSeedCatalog.DemoOrganizationDef orgDef : DemoSeedCatalog.organizations()) {
            Organization organization = organizationRepository.findBySlug(orgDef.slug())
                    .orElseGet(() -> {
                        Organization created = new Organization();
                        created.setName(orgDef.name());
                        created.setSlug(orgDef.slug());
                        created.setStatus(orgDef.status());
                        return organizationRepository.save(created);
                    });
            organizationsBySlug.put(orgDef.slug(), organization);
        }

        return organizationsBySlug;
    }

    private void seedMemberships(
            Map<String, User> usersByEmail,
            Map<String, Organization> organizationsBySlug
    ) {
        for (DemoSeedCatalog.DemoMembershipDef membershipDef : DemoSeedCatalog.memberships()) {
            User user = requireUser(usersByEmail, membershipDef.userEmail());
            Organization organization = requireOrganization(organizationsBySlug, membershipDef.orgSlug());
            Role role = roleRepository.findByCode(membershipDef.roleCode())
                    .orElseThrow(() -> new IllegalStateException(
                            "Missing organization role: " + membershipDef.roleCode()
                    ));
            roleAssignmentValidator.validateOrganizationRole(role);

            if (membershipRepository.findByUserIdAndOrganizationId(user.getId(), organization.getId()).isPresent()) {
                continue;
            }

            Membership membership = new Membership();
            membership.setUser(user);
            membership.setOrganization(organization);
            membership.setRole(role);
            membership.setStatus(membershipDef.status());
            membershipRepository.save(membership);
        }
    }

    private Map<String, ApiService> seedServices(Map<String, Organization> organizationsBySlug) {
        Map<String, ApiService> servicesByKey = new HashMap<>();

        for (DemoSeedCatalog.DemoServiceDef serviceDef : DemoSeedCatalog.services()) {
            Organization organization = requireOrganization(organizationsBySlug, serviceDef.orgSlug());
            ApiService service = apiServiceRepository
                    .findByOrganizationIdAndSlug(organization.getId(), serviceDef.slug())
                    .orElseGet(() -> {
                        ApiService created = new ApiService();
                        created.setOrganization(organization);
                        created.setName(serviceDef.name());
                        created.setSlug(serviceDef.slug());
                        created.setBaseUrl(serviceDef.baseUrl());
                        created.setStatus(serviceDef.status());
                        if (serviceDef.hasInternalAuth()) {
                            created.setInternalAuthHeaderName(serviceDef.internalAuthHeaderName());
                            created.setEncryptedInternalSecret(
                                    secretEncryptionService.encrypt(serviceDef.internalSecretPlaintext())
                            );
                        }
                        return apiServiceRepository.save(created);
                    });
            servicesByKey.put(serviceKey(serviceDef.orgSlug(), serviceDef.slug()), service);
        }

        return servicesByKey;
    }

    private void seedRoutes(Map<String, ApiService> servicesByKey) {
        for (DemoSeedCatalog.DemoRouteDef routeDef : DemoSeedCatalog.routes()) {
            ApiService apiService = requireService(servicesByKey, routeDef.orgSlug(), routeDef.serviceSlug());
            String pathPattern = normalizePathPattern(routeDef.pathPattern());
            String requiredScope = normalizeRequiredScope(routeDef.requiredScope());

            if (routeRuleRepository.existsByApiServiceIdAndMethodAndPathPatternAndDeletedAtIsNull(
                    apiService.getId(), routeDef.method(), pathPattern)) {
                continue;
            }

            RouteRule routeRule = new RouteRule();
            routeRule.setApiService(apiService);
            routeRule.setMethod(routeDef.method());
            routeRule.setPathPattern(pathPattern);
            routeRule.setRequiredScope(requiredScope);
            routeRule.setActive(true);
            routeRuleRepository.save(routeRule);
        }
    }

    private Map<String, ApiConsumer> seedConsumers(Map<String, Organization> organizationsBySlug) {
        Map<String, ApiConsumer> consumersByKey = new HashMap<>();

        for (DemoSeedCatalog.DemoConsumerDef consumerDef : DemoSeedCatalog.consumers()) {
            Organization organization = requireOrganization(organizationsBySlug, consumerDef.orgSlug());
            String consumerKey = consumerKey(consumerDef.orgSlug(), consumerDef.name());

            ApiConsumer consumer = findConsumerByOrganizationAndName(organization.getId(), consumerDef.name())
                    .orElseGet(() -> {
                        ApiConsumer created = new ApiConsumer();
                        created.setOrganization(organization);
                        created.setName(consumerDef.name());
                        created.setType(consumerDef.type());
                        created.setStatus(consumerDef.status());
                        return apiConsumerRepository.save(created);
                    });
            consumersByKey.put(consumerKey, consumer);
        }

        return consumersByKey;
    }

    private void seedApiKeys(
            Map<String, Organization> organizationsBySlug,
            Map<String, ApiService> servicesByKey,
            Map<String, ApiConsumer> consumersByKey,
            User demoCreator
    ) {
        for (DemoSeedCatalog.DemoApiKeyDef keyDef : DemoSeedCatalog.apiKeys()) {
            Organization organization = requireOrganization(organizationsBySlug, keyDef.orgSlug());
            ApiService apiService = requireService(servicesByKey, keyDef.orgSlug(), keyDef.serviceSlug());
            ApiConsumer apiConsumer = requireConsumer(consumersByKey, keyDef.orgSlug(), keyDef.consumerName());

            ApiKey apiKey = findApiKeyByServiceAndName(apiService.getId(), keyDef.name())
                    .orElseGet(() -> createApiKey(
                            organization,
                            apiService,
                            apiConsumer,
                            demoCreator,
                            keyDef
                    ));

            if (keyDef.rateLimitPolicy() != null
                    && !apiRateLimitPolicyRepository.existsByApiKey_Id(apiKey.getId())) {
                seedRateLimitPolicy(apiKey, keyDef.rateLimitPolicy());
            }
        }
    }

    private ApiKey createApiKey(
            Organization organization,
            ApiService apiService,
            ApiConsumer apiConsumer,
            User demoCreator,
            DemoSeedCatalog.DemoApiKeyDef keyDef
    ) {
        String rawKey = keyDef.rawKey();
        String lookupPrefix = rawKey.substring(0, Math.min(LOOKUP_PREFIX_LENGTH, rawKey.length()));

        ApiKey apiKey = new ApiKey();
        apiKey.setOrganization(organization);
        apiKey.setApiService(apiService);
        apiKey.setCreatedByUser(demoCreator);
        apiKey.setApiConsumer(apiConsumer);
        apiKey.setName(keyDef.name());
        apiKey.setKeyPrefix(lookupPrefix);
        apiKey.setKeyHash(passwordEncoder.encode(rawKey));
        apiKey.setScopes(keyDef.scopesCsv());
        apiKey.setStatus(keyDef.status());

        if (keyDef.expiresDaysAgo() != null) {
            apiKey.setExpiresAt(LocalDateTime.now().minusDays(keyDef.expiresDaysAgo()));
        }

        return apiKeyRepository.save(apiKey);
    }

    private void seedRateLimitPolicy(ApiKey apiKey, DemoSeedCatalog.DemoRateLimitPolicyDef policyDef) {
        ApiRateLimitPolicy policy = new ApiRateLimitPolicy();
        policy.setApiKey(apiKey);
        policy.setRequestLimit(policyDef.requestLimit());
        policy.setWindowUnit(policyDef.windowUnit());
        policy.setWindowSize(policyDef.windowSize());
        policy.setActive(policyDef.active());
        apiRateLimitPolicyRepository.save(policy);
    }

    private void logDemoCredentialsAndKeys() {
        List<String> orgSlugs = DemoSeedCatalog.organizations().stream()
                .map(DemoSeedCatalog.DemoOrganizationDef::slug)
                .toList();
        List<String> keyReferences = DemoSeedCatalog.apiKeys().stream()
                .map(DemoSeedCatalog.DemoApiKeyDef::logReference)
                .toList();

        log.info("""
                
                === Gatekeeper Demo Seed ===
                Login password (all demo users): {}
                Organizations: {}
                Sample API keys:
                  {}
                """,
                DemoSeedCatalog.DEMO_PASSWORD,
                String.join(", ", orgSlugs),
                String.join("\n  ", keyReferences)
        );
    }

    private Optional<ApiConsumer> findConsumerByOrganizationAndName(UUID organizationId, String name) {
        Specification<ApiConsumer> spec = ApiConsumerSpecification.forOrganization(organizationId)
                .and(exactConsumerName(name));
        return apiConsumerRepository.findAll(spec).stream().findFirst();
    }

    private Optional<ApiKey> findApiKeyByServiceAndName(UUID apiServiceId, String name) {
        Specification<ApiKey> spec = ApiKeySpecification.forApiService(apiServiceId)
                .and(exactApiKeyName(name));
        return apiKeyRepository.findAll(spec).stream().findFirst();
    }

    private static Specification<ApiConsumer> exactConsumerName(String name) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(criteriaBuilder.lower(root.get("name")), name.toLowerCase());
    }

    private static Specification<ApiKey> exactApiKeyName(String name) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(criteriaBuilder.lower(root.get("name")), name.toLowerCase());
    }

    private static User requireUser(Map<String, User> usersByEmail, String email) {
        User user = usersByEmail.get(email);
        if (user == null) {
            throw new IllegalStateException("Demo user not seeded: " + email);
        }
        return user;
    }

    private static Organization requireOrganization(Map<String, Organization> organizationsBySlug, String slug) {
        Organization organization = organizationsBySlug.get(slug);
        if (organization == null) {
            throw new IllegalStateException("Demo organization not seeded: " + slug);
        }
        return organization;
    }

    private static ApiService requireService(
            Map<String, ApiService> servicesByKey,
            String orgSlug,
            String serviceSlug
    ) {
        ApiService service = servicesByKey.get(serviceKey(orgSlug, serviceSlug));
        if (service == null) {
            throw new IllegalStateException("Demo service not seeded: " + orgSlug + "/" + serviceSlug);
        }
        return service;
    }

    private static ApiConsumer requireConsumer(
            Map<String, ApiConsumer> consumersByKey,
            String orgSlug,
            String consumerName
    ) {
        ApiConsumer consumer = consumersByKey.get(consumerKey(orgSlug, consumerName));
        if (consumer == null) {
            throw new IllegalStateException("Demo consumer not seeded: " + orgSlug + "/" + consumerName);
        }
        return consumer;
    }

    private static String serviceKey(String orgSlug, String serviceSlug) {
        return orgSlug + ":" + serviceSlug;
    }

    private static String consumerKey(String orgSlug, String consumerName) {
        return orgSlug + ":" + consumerName;
    }

    private static String normalizePathPattern(String pathPattern) {
        if (pathPattern == null || pathPattern.isBlank()) {
            throw new IllegalStateException("Path pattern is required");
        }

        String normalized = pathPattern.trim();
        if (!normalized.startsWith("/")) {
            throw new IllegalStateException("Path pattern must start with '/'");
        }

        validatePathPatternSyntax(normalized);
        return normalized;
    }

    private static void validatePathPatternSyntax(String pathPattern) {
        String samplePath = pathPattern
                .replace("**", "sample")
                .replace("*", "sample")
                .replaceAll("\\{[^}]+\\}", "sample");

        try {
            if (!PATH_MATCHER.match(pathPattern, samplePath)) {
                throw new IllegalStateException("Invalid path pattern: " + pathPattern);
            }
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Invalid path pattern: " + ex.getMessage(), ex);
        }
    }

    private static String normalizeRequiredScope(String requiredScope) {
        if (requiredScope == null || requiredScope.isBlank()) {
            throw new IllegalStateException("Required scope is required");
        }
        return requiredScope.trim();
    }
}
