package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.analytics.AnalyticsFilterCriteria;
import com.ga.gatekeeper.analytics.AnalyticsQuerySupport;
import com.ga.gatekeeper.repository.ApiKeyRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.RouteRuleRepository;
import com.ga.gatekeeper.repository.UserRepository;
import com.ga.gatekeeper.repository.analytics.UsageLogAnalyticsRepository;
import com.ga.gatekeeper.repository.analytics.projection.AnalyticsOrganizationBreakdownProjection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DemoSeeder integration tests")
class DemoSeederIntegrationTest {

    private static final String DEMO_EMAIL_SUFFIX = "@gatekeeper.demo";
    private static final String ENCRYPTION_SECRET = "app.encryption.secret=abcdefghijklmnopqrstuvwxyz123456";
    private static final String JWT_SECRET = "jwt.secret=cdV+woOSeK8paiWA6XjpD03SkWz4FeieoMS5wkjCSfs=";

    static void ensureOrganizationStatusConstraint(JdbcTemplate jdbcTemplate) {
        jdbcTemplate.execute("ALTER TABLE organizations DROP CONSTRAINT IF EXISTS organizations_status_check");
        jdbcTemplate.execute("""
                ALTER TABLE organizations ADD CONSTRAINT organizations_status_check
                CHECK (status IN ('ACTIVE', 'SUSPENDED'))
                """);
    }

    static void cleanupDemoSeedData(JdbcTemplate jdbcTemplate) {
        List<String> orgSlugs = DemoSeedCatalog.organizations().stream()
                .map(DemoSeedCatalog.DemoOrganizationDef::slug)
                .toList();
        String slugList = orgSlugs.stream()
                .map(slug -> "'" + slug + "'")
                .collect(Collectors.joining(", "));

        jdbcTemplate.update("DELETE FROM usage_logs WHERE request_id LIKE ?", DemoSeedCatalog.USAGE_LOG_REQUEST_ID_PREFIX + "%");
        jdbcTemplate.update("""
                DELETE FROM api_rate_limit_policies
                WHERE api_key_id IN (
                    SELECT ak.id FROM api_keys ak
                    JOIN organizations o ON ak.organization_id = o.id
                    WHERE o.slug IN (%s)
                )
                """.formatted(slugList));
        jdbcTemplate.update("""
                DELETE FROM api_keys
                WHERE organization_id IN (SELECT id FROM organizations WHERE slug IN (%s))
                """.formatted(slugList));
        jdbcTemplate.update("""
                DELETE FROM route_rules
                WHERE api_service_id IN (
                    SELECT s.id FROM api_services s
                    JOIN organizations o ON s.organization_id = o.id
                    WHERE o.slug IN (%s)
                )
                """.formatted(slugList));
        jdbcTemplate.update("""
                DELETE FROM api_consumers
                WHERE organization_id IN (SELECT id FROM organizations WHERE slug IN (%s))
                """.formatted(slugList));
        jdbcTemplate.update("""
                DELETE FROM api_services
                WHERE organization_id IN (SELECT id FROM organizations WHERE slug IN (%s))
                """.formatted(slugList));
        jdbcTemplate.update("""
                DELETE FROM memberships
                WHERE organization_id IN (SELECT id FROM organizations WHERE slug IN (%s))
                """.formatted(slugList));
        jdbcTemplate.update("""
                DELETE FROM user_platform_roles
                WHERE user_id IN (SELECT id FROM users WHERE email LIKE ?)
                """, "%" + DEMO_EMAIL_SUFFIX);
        jdbcTemplate.update("DELETE FROM users WHERE email LIKE ?", "%" + DEMO_EMAIL_SUFFIX);
        jdbcTemplate.update("DELETE FROM organizations WHERE slug IN (%s)".formatted(slugList));
    }

    static long countDemoUsers(JdbcTemplate jdbcTemplate) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email LIKE ?",
                Long.class,
                "%" + DEMO_EMAIL_SUFFIX
        );
        return count != null ? count : 0L;
    }

    static long countDemoUsageLogs(JdbcTemplate jdbcTemplate) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM usage_logs WHERE request_id LIKE ?",
                Long.class,
                DemoSeedCatalog.USAGE_LOG_REQUEST_ID_PREFIX + "%"
        );
        return count != null ? count : 0L;
    }

    @Nested
    @DisplayName("when enabled in dev profile")
    @SpringBootTest(properties = {
            "app.run-seeders=false",
            "app.demo-seed.enabled=true"
    })
    @TestPropertySource(properties = ENCRYPTION_SECRET)
    @Transactional
    class WhenEnabledInDevProfile {

        @Autowired
        private DemoSeeder demoSeeder;

        @Autowired
        private PlatformRoleSeeder platformRoleSeeder;

        @Autowired
        private OrganizationRoleSeeder organizationRoleSeeder;

        @Autowired
        private PermissionSeeder permissionSeeder;

        @Autowired
        private RolePermissionSeeder rolePermissionSeeder;

        @Autowired
        private UserRepository userRepository;

        @Autowired
        private OrganizationRepository organizationRepository;

        @Autowired
        private ApiServiceRepository apiServiceRepository;

        @Autowired
        private ApiKeyRepository apiKeyRepository;

        @Autowired
        private RouteRuleRepository routeRuleRepository;

        @Autowired
        private UsageLogAnalyticsRepository usageLogAnalyticsRepository;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @BeforeEach
        void setUp() {
            ensureOrganizationStatusConstraint(jdbcTemplate);
            cleanupDemoSeedData(jdbcTemplate);
            platformRoleSeeder.seed();
            organizationRoleSeeder.seed();
            permissionSeeder.seed();
            rolePermissionSeeder.seed();
        }

        @Test
        @DisplayName("Should seed demo users, orgs, services, keys, and usage logs")
        void shouldSeedDemoDataWhenEnabled() {
            demoSeeder.seed();

            assertThat(countDemoUsers(jdbcTemplate)).isEqualTo(DemoSeedCatalog.users().size());
            assertThat(userRepository.findByEmail(DemoSeedCatalog.PRIMARY_MARKER_EMAIL)).isPresent();

            for (DemoSeedCatalog.DemoOrganizationDef orgDef : DemoSeedCatalog.organizations()) {
                assertThat(organizationRepository.findBySlug(orgDef.slug())).isPresent();
            }

            assertThat(apiServiceRepository.count()).isGreaterThanOrEqualTo(DemoSeedCatalog.services().size());
            assertThat(apiKeyRepository.count()).isGreaterThanOrEqualTo(DemoSeedCatalog.apiKeys().size());
            assertThat(routeRuleRepository.count()).isGreaterThanOrEqualTo(DemoSeedCatalog.routes().size());
            assertThat(countDemoUsageLogs(jdbcTemplate)).isGreaterThan(0);

            AnalyticsFilterCriteria criteria = AnalyticsQuerySupport.buildPlatformFilterCriteria(
                    null,
                    LocalDateTime.now().minusDays(AnalyticsQuerySupport.DEFAULT_DATE_RANGE_DAYS),
                    LocalDateTime.now(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null
            );
            List<AnalyticsOrganizationBreakdownProjection> orgBreakdown =
                    usageLogAnalyticsRepository.getOrganizationBreakdown(criteria);

            UUID acmeOrgId = organizationRepository.findBySlug("acme-fintech").orElseThrow().getId();
            assertThat(orgBreakdown)
                    .anyMatch(item -> item.organizationId().equals(acmeOrgId) && item.requestCount() > 0);
        }

        @Test
        @DisplayName("Should be idempotent on second seeder run")
        void shouldBeIdempotentOnSecondRun() {
            demoSeeder.seed();

            long demoUserCount = countDemoUsers(jdbcTemplate);
            long demoOrgCount = countDemoOrganizations();
            long apiKeyCount = apiKeyRepository.count();
            long usageLogCount = countDemoUsageLogs(jdbcTemplate);

            demoSeeder.seed();

            assertThat(countDemoUsers(jdbcTemplate)).isEqualTo(demoUserCount);
            assertThat(countDemoOrganizations()).isEqualTo(demoOrgCount);
            assertThat(apiKeyRepository.count()).isEqualTo(apiKeyCount);
            assertThat(countDemoUsageLogs(jdbcTemplate)).isEqualTo(usageLogCount);
        }

        private long countDemoOrganizations() {
            return DemoSeedCatalog.organizations().stream()
                    .filter(orgDef -> organizationRepository.findBySlug(orgDef.slug()).isPresent())
                    .count();
        }
    }

    @Nested
    @DisplayName("when disabled")
    @SpringBootTest(properties = {
            "app.run-seeders=false",
            "app.demo-seed.enabled=false"
    })
    @TestPropertySource(properties = ENCRYPTION_SECRET)
    @Transactional
    class WhenDisabled {

        @Autowired
        private DemoSeeder demoSeeder;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Test
        @DisplayName("Should skip seeding when app.demo-seed.enabled=false")
        void shouldSkipWhenDisabled() {
            long demoUsersBefore = countDemoUsers(jdbcTemplate);

            demoSeeder.seed();

            assertThat(countDemoUsers(jdbcTemplate)).isEqualTo(demoUsersBefore);
        }
    }

    @Nested
    @DisplayName("when not dev profile")
    @SpringBootTest(properties = {
            "spring.profiles.active=test",
            "app.run-seeders=false",
            "app.demo-seed.enabled=true"
    })
    @TestPropertySource(
            locations = "classpath:application-dev.properties",
            properties = {
                    "spring.profiles.active=test",
                    ENCRYPTION_SECRET,
                    JWT_SECRET
            }
    )
    @Transactional
    class WhenNotDevProfile {

        @Autowired
        private DemoSeeder demoSeeder;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Test
        @DisplayName("Should skip seeding outside dev profile even when enabled")
        void shouldSkipWhenNotDevProfile() {
            long demoUsersBefore = countDemoUsers(jdbcTemplate);

            demoSeeder.seed();

            assertThat(countDemoUsers(jdbcTemplate)).isEqualTo(demoUsersBefore);
        }
    }
}
