package com.ga.gatekeeper.specification;

import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiConsumerType;
import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiKeyStatus;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.OrganizationStatus;
import com.ga.gatekeeper.model.UsageLog;
import com.ga.gatekeeper.model.User;
import com.ga.gatekeeper.repository.ApiConsumerRepository;
import com.ga.gatekeeper.repository.ApiKeyRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.repository.UsageLogRepository;
import com.ga.gatekeeper.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@TestPropertySource(properties = "app.encryption.secret=abcdefghijklmnopqrstuvwxyz123456")
class UsageLogSpecificationTest {

    @Autowired
    private UsageLogRepository usageLogRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private ApiServiceRepository apiServiceRepository;

    @Autowired
    private ApiConsumerRepository apiConsumerRepository;

    @Autowired
    private ApiKeyRepository apiKeyRepository;

    @Autowired
    private UserRepository userRepository;

    private Organization organizationA;
    private Organization organizationB;
    private ApiService serviceA;
    private ApiConsumer consumerA;
    private ApiKey apiKeyA;
    private UsageLog successLog;
    private UsageLog rateLimitedLog;
    private UsageLog otherOrgLog;

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setEmail("usage-log-spec-" + UUID.randomUUID() + "@example.com");
        user.setPassword("hashed");
        user.setFullName("Spec Test User");
        user.setEmailVerified(true);
        user = userRepository.save(user);

        organizationA = saveOrganization("Usage Log Org A", "usage-log-org-a-" + UUID.randomUUID());
        organizationB = saveOrganization("Usage Log Org B", "usage-log-org-b-" + UUID.randomUUID());

        serviceA = saveService(organizationA, "Payments", "payments-" + UUID.randomUUID());
        consumerA = saveConsumer(organizationA, "Mobile App");
        apiKeyA = saveApiKey(organizationA, serviceA, consumerA, user, "Production Key");

        ApiService serviceB = saveService(organizationB, "Billing", "billing-" + UUID.randomUUID());
        ApiConsumer consumerB = saveConsumer(organizationB, "Partner");
        ApiKey apiKeyB = saveApiKey(organizationB, serviceB, consumerB, user, "Partner Key");

        successLog = saveUsageLog(
                organizationA,
                serviceA,
                consumerA,
                apiKeyA,
                "req-success",
                "/v1/transactions/1",
                "http://upstream/v1/transactions/1",
                HttpMethod.GET,
                200,
                false,
                null
        );

        rateLimitedLog = saveUsageLog(
                organizationA,
                serviceA,
                consumerA,
                apiKeyA,
                "req-rate-limited",
                "/v1/transactions/2",
                "http://upstream/v1/transactions/2",
                HttpMethod.GET,
                429,
                true,
                "rate_limit_exceeded"
        );

        otherOrgLog = saveUsageLog(
                organizationB,
                serviceB,
                consumerB,
                apiKeyB,
                "req-other-org",
                "/v1/invoices/1",
                "http://upstream/v1/invoices/1",
                HttpMethod.GET,
                200,
                false,
                null
        );
    }

    @Test
    @DisplayName("Should restrict results to the requested organization")
    void shouldFilterByOrganization() {
        List<UsageLog> results = usageLogRepository.findAll(
                UsageLogSpecification.forOrganization(organizationA.getId())
        );

        assertThat(results)
                .extracting(UsageLog::getId)
                .containsExactlyInAnyOrder(successLog.getId(), rateLimitedLog.getId())
                .doesNotContain(otherOrgLog.getId());
    }

    @Test
    @DisplayName("Should return all organizations when optional organization filter is null")
    void shouldReturnAllOrganizationsWhenOptionalFilterIsNull() {
        List<UsageLog> results = usageLogRepository.findAll(
                UsageLogSpecification.withOptionalOrganization(null)
        );

        assertThat(results)
                .extracting(UsageLog::getId)
                .contains(successLog.getId(), rateLimitedLog.getId(), otherOrgLog.getId());
    }

    @Test
    @DisplayName("Should restrict results when optional organization filter is provided")
    void shouldFilterByOptionalOrganization() {
        List<UsageLog> results = usageLogRepository.findAll(
                UsageLogSpecification.withOptionalOrganization(organizationB.getId())
        );

        assertThat(results)
                .extracting(log -> log.getOrganization().getId())
                .containsOnly(organizationB.getId());
        assertThat(results)
                .extracting(UsageLog::getId)
                .contains(otherOrgLog.getId());
    }

    @Test
    @DisplayName("Should filter by service, consumer, API key, status, rate limit, method, and error code")
    void shouldApplySearchCriteriaFilters() {
        assertThat(findByCriteria(
                serviceA.getId(), null, null, null, null, null, null, null, null
        )).extracting(UsageLog::getId)
                .containsExactlyInAnyOrder(successLog.getId(), rateLimitedLog.getId());

        assertThat(findByCriteria(
                null, consumerA.getId(), null, null, null, null, null, null, null
        )).extracting(UsageLog::getId)
                .containsExactlyInAnyOrder(successLog.getId(), rateLimitedLog.getId());

        assertThat(findByCriteria(
                null, null, apiKeyA.getId(), null, null, null, null, null, null
        )).extracting(UsageLog::getId)
                .containsExactlyInAnyOrder(successLog.getId(), rateLimitedLog.getId());

        assertThat(findByCriteria(
                null, null, null, 429, null, null, null, null, null
        )).containsExactly(rateLimitedLog);

        assertThat(findByCriteria(
                null, null, null, null, true, null, null, null, null
        )).containsExactly(rateLimitedLog);

        assertThat(findByCriteria(
                null, null, null, null, null, HttpMethod.GET, null, null, null
        )).extracting(UsageLog::getId)
                .containsExactlyInAnyOrder(successLog.getId(), rateLimitedLog.getId());

        assertThat(findByCriteria(
                null, null, null, null, null, null, "rate_limit_exceeded", null, null
        )).containsExactly(rateLimitedLog);
    }

    @Test
    @DisplayName("Should filter by createdAt range")
    void shouldFilterByCreatedAtRange() {
        LocalDateTime from = LocalDateTime.now().minusMinutes(5);
        LocalDateTime to = LocalDateTime.now().plusMinutes(5);

        assertThat(findByCriteria(
                null, null, null, null, null, null, null, from, to
        )).extracting(UsageLog::getId)
                .containsExactlyInAnyOrder(successLog.getId(), rateLimitedLog.getId());

        assertThat(findByCriteria(
                null, null, null, null, null, null, null, to.plusMinutes(1), null
        )).isEmpty();
    }

    @Test
    @DisplayName("Should search path, request id, and target URL case-insensitively")
    void shouldSearchPathRequestIdAndTargetUrl() {
        assertThat(findBySearch("TRANSACTIONS/1")).containsExactly(successLog);
        assertThat(findBySearch("req-success")).containsExactly(successLog);
        assertThat(findBySearch("UPSTREAM/V1/TRANSACTIONS/1")).containsExactly(successLog);
        assertThat(findBySearch("   "))
                .extracting(UsageLog::getId)
                .containsExactlyInAnyOrder(successLog.getId(), rateLimitedLog.getId());
    }

    private List<UsageLog> findByCriteria(
            UUID serviceId,
            UUID consumerId,
            UUID apiKeyId,
            Integer statusCode,
            Boolean rateLimited,
            HttpMethod method,
            String errorCode,
            LocalDateTime createdFrom,
            LocalDateTime createdTo
    ) {
        Specification<UsageLog> spec = UsageLogSpecification.forOrganization(organizationA.getId())
                .and(UsageLogSpecification.withSearchCriteria(
                        serviceId,
                        consumerId,
                        apiKeyId,
                        statusCode,
                        rateLimited,
                        method,
                        errorCode,
                        createdFrom,
                        createdTo
                ));

        return usageLogRepository.findAll(spec);
    }

    private List<UsageLog> findBySearch(String search) {
        Specification<UsageLog> spec = UsageLogSpecification.forOrganization(organizationA.getId())
                .and(UsageLogSpecification.withGeneralSearch(search));

        return usageLogRepository.findAll(spec);
    }

    private Organization saveOrganization(String name, String slug) {
        Organization organization = new Organization();
        organization.setName(name);
        organization.setSlug(slug);
        organization.setStatus(OrganizationStatus.ACTIVE);
        return organizationRepository.save(organization);
    }

    private ApiService saveService(Organization organization, String name, String slug) {
        ApiService apiService = new ApiService();
        apiService.setOrganization(organization);
        apiService.setName(name);
        apiService.setSlug(slug);
        apiService.setBaseUrl("http://localhost:9090");
        apiService.setStatus(ApiServiceStatus.ACTIVE);
        return apiServiceRepository.save(apiService);
    }

    private ApiConsumer saveConsumer(Organization organization, String name) {
        ApiConsumer apiConsumer = new ApiConsumer();
        apiConsumer.setOrganization(organization);
        apiConsumer.setName(name);
        apiConsumer.setType(ApiConsumerType.INTERNAL);
        apiConsumer.setStatus(ApiConsumerStatus.ACTIVE);
        return apiConsumerRepository.save(apiConsumer);
    }

    private ApiKey saveApiKey(
            Organization organization,
            ApiService apiService,
            ApiConsumer apiConsumer,
            User user,
            String name
    ) {
        ApiKey apiKey = new ApiKey();
        apiKey.setOrganization(organization);
        apiKey.setApiService(apiService);
        apiKey.setApiConsumer(apiConsumer);
        apiKey.setCreatedByUser(user);
        apiKey.setName(name);
        apiKey.setKeyPrefix("gk_live_spec");
        apiKey.setKeyHash("hash");
        apiKey.setScopes("transactions.read");
        apiKey.setStatus(ApiKeyStatus.ACTIVE);
        return apiKeyRepository.save(apiKey);
    }

    private UsageLog saveUsageLog(
            Organization organization,
            ApiService apiService,
            ApiConsumer apiConsumer,
            ApiKey apiKey,
            String requestId,
            String path,
            String targetUrl,
            HttpMethod method,
            int statusCode,
            boolean rateLimited,
            String errorCode
    ) {
        UsageLog usageLog = new UsageLog();
        usageLog.setOrganization(organization);
        usageLog.setApiService(apiService);
        usageLog.setApiConsumer(apiConsumer);
        usageLog.setApiKey(apiKey);
        usageLog.setRequestId(requestId);
        usageLog.setPath(path);
        usageLog.setTargetUrl(targetUrl);
        usageLog.setMethod(method);
        usageLog.setStatusCode(statusCode);
        usageLog.setResponseTimeMs(12);
        usageLog.setRateLimited(rateLimited);
        usageLog.setErrorCode(errorCode);
        return usageLogRepository.save(usageLog);
    }
}
