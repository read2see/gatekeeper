package com.ga.gatekeeper.seed;

import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.repository.ApiKeyRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.specification.ApiKeySpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

@Component
public class DemoUsageLogGenerator {

    private static final Logger log = LoggerFactory.getLogger(DemoUsageLogGenerator.class);

    private static final int TOTAL_LOGS = 2_500;
    private static final int BATCH_SIZE = 500;
    private static final int HISTORY_DAYS = 120;
    private static final int EDU_CLOUD_SUSPENSION_DAYS_AGO = 45;
    private static final int RETAIL_RECENT_WINDOW_DAYS = 30;
    private static final double RETAIL_RECENT_SHARE = 0.70;
    private static final long RANDOM_SEED = 42L;

    private static final String INSERT_SQL = """
            INSERT INTO usage_logs (
                id, organization_id, api_service_id, api_consumer_id, api_key_id,
                request_id, method, path, target_url, status_code, response_time_ms,
                rate_limited, client_ip, user_agent, error_code, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String[] USER_AGENTS = {
            "GatekeeperMobileSDK/2.4.1 (iOS)",
            "GatekeeperMobileSDK/2.4.0 (Android)",
            "curl/8.5.0 (partner-integration)",
            "Mozilla/5.0 (Dashboard; Chrome 122)",
            "GatekeeperBatchWorker/1.0"
    };

    private static final String[] CLIENT_IPS = {
            "10.0.12.44", "10.0.18.91", "10.1.0.15", "172.16.4.22", "172.16.8.77",
            "192.168.1.10", "192.168.2.55", "192.168.10.3", "10.20.30.40", "172.31.0.8"
    };

    private final JdbcTemplate jdbcTemplate;
    private final OrganizationRepository organizationRepository;
    private final ApiServiceRepository apiServiceRepository;
    private final ApiKeyRepository apiKeyRepository;

    public DemoUsageLogGenerator(
            JdbcTemplate jdbcTemplate,
            OrganizationRepository organizationRepository,
            ApiServiceRepository apiServiceRepository,
            ApiKeyRepository apiKeyRepository
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.organizationRepository = organizationRepository;
        this.apiServiceRepository = apiServiceRepository;
        this.apiKeyRepository = apiKeyRepository;
    }

    @Transactional
    public void generateIfAbsent() {
        if (demoLogsExist()) {
            log.info("DemoUsageLogGenerator: skipped, demo usage logs already exist");
            return;
        }

        log.info("DemoUsageLogGenerator: generating {} usage logs", TOTAL_LOGS);

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        Random random = new Random(RANDOM_SEED);
        Map<String, Integer> requestIdCounters = new HashMap<>();
        List<LogRow> rows = new ArrayList<>(TOTAL_LOGS);

        rows.addAll(generateAcmeLogs(now, random, requestIdCounters));
        rows.addAll(generateHealthBridgeLogs(now, random, requestIdCounters));
        rows.addAll(generateRetailPilotLogs(now, random, requestIdCounters));
        rows.addAll(generateLogiTrackLogs(now, random, requestIdCounters));
        rows.addAll(generateEduCloudLogs(now, random, requestIdCounters));

        batchInsert(rows);
        log.info("DemoUsageLogGenerator: inserted {} usage logs", rows.size());
    }

    private boolean demoLogsExist() {
        Boolean exists = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM usage_logs WHERE request_id LIKE ? LIMIT 1)",
                Boolean.class,
                DemoSeedCatalog.USAGE_LOG_REQUEST_ID_PREFIX + "%"
        );
        return Boolean.TRUE.equals(exists);
    }

    private void batchInsert(List<LogRow> rows) {
        for (int offset = 0; offset < rows.size(); offset += BATCH_SIZE) {
            List<LogRow> batch = rows.subList(offset, Math.min(offset + BATCH_SIZE, rows.size()));
            jdbcTemplate.batchUpdate(INSERT_SQL, batch, batch.size(), (ps, row) -> {
                ps.setObject(1, row.id());
                ps.setObject(2, row.organizationId());
                ps.setObject(3, row.apiServiceId());
                ps.setObject(4, row.apiConsumerId());
                ps.setObject(5, row.apiKeyId());
                ps.setString(6, row.requestId());
                ps.setString(7, row.method().name());
                ps.setString(8, row.path());
                ps.setString(9, row.targetUrl());
                ps.setInt(10, row.statusCode());
                ps.setInt(11, row.responseTimeMs());
                ps.setBoolean(12, row.rateLimited());
                ps.setString(13, row.clientIp());
                ps.setString(14, row.userAgent());
                ps.setString(15, row.errorCode());
                ps.setTimestamp(16, Timestamp.valueOf(row.createdAt()));
            });
        }
    }

    private List<LogRow> generateAcmeLogs(
            LocalDateTime now,
            Random random,
            Map<String, Integer> requestIdCounters
    ) {
        ResolvedOrgContext context = resolveOrgContext("acme-fintech");
        ApiKey mobileRead = requireApiKey(context, "payments", "Acme Mobile Read");
        ApiKey mobileWrite = requireApiKey(context, "payments", "Acme Mobile Write");
        ApiKey expiredInternal = requireApiKey(context, "accounts", "Acme Expired Internal");
        ApiService payments = requireService(context, "payments");
        ApiService accounts = requireService(context, "accounts");
        ApiService fraudScoring = requireService(context, "fraud-scoring");

        int count = (int) Math.round(TOTAL_LOGS * 0.40);
        List<LogRow> rows = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            LocalDateTime createdAt = randomTimestampInWindow(now, HISTORY_DAYS, random);
            double roll = random.nextDouble();

            if (roll < 0.30) {
                rows.add(buildAcmePaymentsGet(context, payments, pickAcmeReadKey(random, mobileRead, mobileWrite),
                        createdAt, random, requestIdCounters, false));
            } else if (roll < 0.45) {
                rows.add(buildAcmePaymentsGet(context, payments, pickAcmeReadKey(random, mobileRead, mobileWrite),
                        createdAt, random, requestIdCounters, true));
            } else if (roll < 0.60) {
                rows.add(buildAcmePaymentsPost(context, payments, mobileWrite, createdAt, random, requestIdCounters));
            } else if (roll < 0.80) {
                rows.add(buildAcmeAccountsGet(context, accounts, expiredInternal, createdAt, random, requestIdCounters));
            } else if (roll < 0.90) {
                rows.add(buildAcmeFraudAnalyze(context, fraudScoring, mobileWrite, createdAt, random, requestIdCounters));
            } else {
                rows.add(buildAcmePaymentsGet(context, payments, mobileRead, createdAt, random, requestIdCounters, false));
            }
        }

        return rows;
    }

    private List<LogRow> generateHealthBridgeLogs(
            LocalDateTime now,
            Random random,
            Map<String, Integer> requestIdCounters
    ) {
        ResolvedOrgContext context = resolveOrgContext("health-bridge");
        ApiKey clinicalKey = requireApiKey(context, "patient-records", "HealthBridge Clinical");
        ApiService patientRecords = requireService(context, "patient-records");
        ApiService appointments = requireService(context, "appointments");

        int count = (int) Math.round(TOTAL_LOGS * 0.20);
        List<LogRow> rows = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            LocalDateTime createdAt = randomHealthBridgeTimestamp(now, random);
            boolean appointmentsPath = random.nextDouble() < 0.15;

            if (appointmentsPath) {
                HttpMethod method = random.nextDouble() < 0.70 ? HttpMethod.POST : HttpMethod.GET;
                String path = method == HttpMethod.POST
                        ? "/v1/appointments"
                        : "/v1/appointments/appt-" + (1000 + random.nextInt(9000));
                int statusCode = pickWeighted(random, new int[]{200, 201, 403}, new double[]{0.70, 0.15, 0.15});
                rows.add(buildRow(
                        context,
                        appointments,
                        clinicalKey,
                        createdAt,
                        random,
                        requestIdCounters,
                        method,
                        path,
                        statusCode,
                        randomResponseTime(random, 40, 220),
                        statusCode == 403 ? "insufficient_scope" : null,
                        false
                ));
            } else {
                String path = random.nextDouble() < 0.25
                        ? "/v1/patients"
                        : "/v1/patients/pat-" + (1000 + random.nextInt(9000));
                int statusCode = pickWeighted(random, new int[]{200, 403, 404}, new double[]{0.85, 0.12, 0.03});
                rows.add(buildRow(
                        context,
                        patientRecords,
                        clinicalKey,
                        createdAt,
                        random,
                        requestIdCounters,
                        HttpMethod.GET,
                        path,
                        statusCode,
                        randomResponseTime(random, 35, 180),
                        errorCodeForStatus(statusCode),
                        false
                ));
            }
        }

        return rows;
    }

    private List<LogRow> generateRetailPilotLogs(
            LocalDateTime now,
            Random random,
            Map<String, Integer> requestIdCounters
    ) {
        ResolvedOrgContext context = resolveOrgContext("retail-pilot");
        ApiKey spikeKey = requireApiKey(context, "orders", "RetailPilot Spike Key");
        ApiService orders = requireService(context, "orders");
        ApiService inventory = requireService(context, "inventory");

        int count = (int) Math.round(TOTAL_LOGS * 0.20);
        List<LogRow> rows = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            LocalDateTime createdAt = randomRetailPilotTimestamp(now, random);
            boolean ordersPath = random.nextDouble() < 0.70;

            if (ordersPath) {
                int statusCode = pickWeighted(random, new int[]{200, 201, 400, 502}, new double[]{0.55, 0.25, 0.12, 0.08});
                rows.add(buildRow(
                        context,
                        orders,
                        spikeKey,
                        createdAt,
                        random,
                        requestIdCounters,
                        HttpMethod.POST,
                        "/v1/orders",
                        statusCode,
                        randomResponseTime(random, 60, 350),
                        statusCode >= 500 ? "upstream_error" : null,
                        false
                ));
            } else {
                int statusCode = pickWeighted(random, new int[]{200, 404}, new double[]{0.92, 0.08});
                rows.add(buildRow(
                        context,
                        inventory,
                        spikeKey,
                        createdAt,
                        random,
                        requestIdCounters,
                        HttpMethod.GET,
                        "/v1/inventory/sku-" + (100 + random.nextInt(9900)),
                        statusCode,
                        randomResponseTime(random, 25, 120),
                        statusCode == 404 ? "route_not_found" : null,
                        false
                ));
            }
        }

        return rows;
    }

    private List<LogRow> generateLogiTrackLogs(
            LocalDateTime now,
            Random random,
            Map<String, Integer> requestIdCounters
    ) {
        ResolvedOrgContext context = resolveOrgContext("logi-track");
        ApiKey telemetryKey = requireApiKey(context, "fleet-telemetry", "LogiTrack Telemetry");
        ApiService fleetTelemetry = requireService(context, "fleet-telemetry");
        ApiService shipments = requireService(context, "shipments");

        int count = (int) Math.round(TOTAL_LOGS * 0.15);
        List<LogRow> rows = new ArrayList<>(count);

        int burstCount = Math.max(1, count / 7);
        int generated = 0;
        LocalDateTime windowStart = now.minusDays(HISTORY_DAYS);

        for (int burst = 0; burst < burstCount && generated < count; burst++) {
            long burstOffsetMinutes = random.nextLong(0, HISTORY_DAYS * 24L * 60L);
            LocalDateTime burstStart = windowStart.plusMinutes(burstOffsetMinutes);
            int burstSize = Math.min(3 + random.nextInt(6), count - generated);

            for (int i = 0; i < burstSize; i++) {
                LocalDateTime createdAt = burstStart.plusMinutes(i * (2 + random.nextInt(4)));
                if (createdAt.isAfter(now)) {
                    createdAt = now.minusMinutes(1 + random.nextInt(60));
                }

                boolean telemetryPath = random.nextDouble() < 0.80;
                if (telemetryPath) {
                    rows.add(buildRow(
                            context,
                            fleetTelemetry,
                            telemetryKey,
                            createdAt,
                            random,
                            requestIdCounters,
                            HttpMethod.GET,
                            "/v1/telemetry/stream",
                            200,
                            randomResponseTime(random, 15, 90),
                            null,
                            false
                    ));
                } else {
                    rows.add(buildRow(
                            context,
                            shipments,
                            telemetryKey,
                            createdAt,
                            random,
                            requestIdCounters,
                            HttpMethod.GET,
                            "/v1/shipments/shp-" + (5000 + random.nextInt(5000)),
                            pickWeighted(random, new int[]{200, 404}, new double[]{0.95, 0.05}),
                            randomResponseTime(random, 30, 150),
                            null,
                            false
                    ));
                }
                generated++;
            }
        }

        while (generated < count) {
            LocalDateTime createdAt = randomTimestampInWindow(now, HISTORY_DAYS, random);
            rows.add(buildRow(
                    context,
                    fleetTelemetry,
                    telemetryKey,
                    createdAt,
                    random,
                    requestIdCounters,
                    HttpMethod.GET,
                    "/v1/telemetry/stream",
                    200,
                    randomResponseTime(random, 15, 90),
                    null,
                    false
            ));
            generated++;
        }

        return rows;
    }

    private List<LogRow> generateEduCloudLogs(
            LocalDateTime now,
            Random random,
            Map<String, Integer> requestIdCounters
    ) {
        ResolvedOrgContext context = resolveOrgContext("edu-cloud");
        ApiKey legacyKey = requireApiKey(context, "courses", "EduCloud Legacy");
        ApiService courses = requireService(context, "courses");

        int count = TOTAL_LOGS - (int) Math.round(TOTAL_LOGS * 0.40)
                - (int) Math.round(TOTAL_LOGS * 0.20)
                - (int) Math.round(TOTAL_LOGS * 0.20)
                - (int) Math.round(TOTAL_LOGS * 0.15);

        List<LogRow> rows = new ArrayList<>(count);
        LocalDateTime earliest = now.minusDays(HISTORY_DAYS);
        LocalDateTime latest = now.minusDays(EDU_CLOUD_SUSPENSION_DAYS_AGO);

        for (int i = 0; i < count; i++) {
            LocalDateTime createdAt = randomTimestampBetween(earliest, latest, random);
            int statusCode = pickWeighted(random, new int[]{200, 403, 500}, new double[]{0.88, 0.07, 0.05});
            rows.add(buildRow(
                    context,
                    courses,
                    legacyKey,
                    createdAt,
                    random,
                    requestIdCounters,
                    HttpMethod.GET,
                    "/v1/courses/crs-" + (100 + random.nextInt(900)),
                    statusCode,
                    randomResponseTime(random, 40, 200),
                    errorCodeForStatus(statusCode),
                    false
            ));
        }

        return rows;
    }

    private LogRow buildAcmePaymentsGet(
            ResolvedOrgContext context,
            ApiService service,
            ApiKey apiKey,
            LocalDateTime createdAt,
            Random random,
            Map<String, Integer> requestIdCounters,
            boolean detailPath
    ) {
        String path = detailPath
                ? "/v1/payments/pmt-" + (10000 + random.nextInt(90000))
                : "/v1/payments";
        int statusCode = pickWeighted(random, new int[]{200, 400, 403, 429, 500}, new double[]{0.55, 0.10, 0.10, 0.15, 0.10});
        boolean rateLimited = statusCode == 429;
        return buildRow(
                context,
                service,
                apiKey,
                createdAt,
                random,
                requestIdCounters,
                HttpMethod.GET,
                path,
                statusCode,
                randomResponseTime(random, 30, 250),
                rateLimited ? "rate_limit_exceeded" : errorCodeForStatus(statusCode),
                rateLimited
        );
    }

    private LogRow buildAcmePaymentsPost(
            ResolvedOrgContext context,
            ApiService service,
            ApiKey apiKey,
            LocalDateTime createdAt,
            Random random,
            Map<String, Integer> requestIdCounters
    ) {
        int statusCode = pickWeighted(random, new int[]{201, 400, 403, 429}, new double[]{0.60, 0.15, 0.10, 0.15});
        boolean rateLimited = statusCode == 429;
        return buildRow(
                context,
                service,
                apiKey,
                createdAt,
                random,
                requestIdCounters,
                HttpMethod.POST,
                "/v1/payments",
                statusCode,
                randomResponseTime(random, 80, 420),
                rateLimited ? "rate_limit_exceeded" : errorCodeForStatus(statusCode),
                rateLimited
        );
    }

    private LogRow buildAcmeAccountsGet(
            ResolvedOrgContext context,
            ApiService service,
            ApiKey apiKey,
            LocalDateTime createdAt,
            Random random,
            Map<String, Integer> requestIdCounters
    ) {
        int statusCode = pickWeighted(random, new int[]{200, 403, 404}, new double[]{0.80, 0.12, 0.08});
        return buildRow(
                context,
                service,
                apiKey,
                createdAt,
                random,
                requestIdCounters,
                HttpMethod.GET,
                "/v1/accounts/acct-" + (1000 + random.nextInt(9000)),
                statusCode,
                randomResponseTime(random, 25, 160),
                errorCodeForStatus(statusCode),
                false
        );
    }

    private LogRow buildAcmeFraudAnalyze(
            ResolvedOrgContext context,
            ApiService service,
            ApiKey apiKey,
            LocalDateTime createdAt,
            Random random,
            Map<String, Integer> requestIdCounters
    ) {
        int statusCode = pickWeighted(random, new int[]{200, 400, 502}, new double[]{0.75, 0.15, 0.10});
        return buildRow(
                context,
                service,
                apiKey,
                createdAt,
                random,
                requestIdCounters,
                HttpMethod.POST,
                "/v1/fraud-scoring/analyze",
                statusCode,
                randomResponseTime(random, 800, 2000),
                statusCode >= 500 ? "upstream_error" : null,
                false
        );
    }

    private static ApiKey pickAcmeReadKey(Random random, ApiKey mobileRead, ApiKey mobileWrite) {
        return random.nextDouble() < 0.85 ? mobileRead : mobileWrite;
    }

    private LogRow buildRow(
            ResolvedOrgContext context,
            ApiService service,
            ApiKey apiKey,
            LocalDateTime createdAt,
            Random random,
            Map<String, Integer> requestIdCounters,
            HttpMethod method,
            String path,
            int statusCode,
            int responseTimeMs,
            String errorCode,
            boolean rateLimited
    ) {
        String requestId = nextRequestId(context.orgSlug(), createdAt, requestIdCounters);
        String targetUrl = service.getBaseUrl() + path;
        return new LogRow(
                UUID.randomUUID(),
                context.organization().getId(),
                service.getId(),
                apiKey.getApiConsumer().getId(),
                apiKey.getId(),
                requestId,
                method,
                path,
                targetUrl,
                statusCode,
                responseTimeMs,
                rateLimited,
                CLIENT_IPS[random.nextInt(CLIENT_IPS.length)],
                USER_AGENTS[random.nextInt(USER_AGENTS.length)],
                errorCode,
                createdAt
        );
    }

    private static String nextRequestId(
            String orgSlug,
            LocalDateTime createdAt,
            Map<String, Integer> counters
    ) {
        String date = createdAt.toLocalDate().toString();
        String counterKey = orgSlug + ":" + date;
        int sequence = counters.merge(counterKey, 1, Integer::sum);
        return DemoSeedCatalog.USAGE_LOG_REQUEST_ID_PREFIX
                + orgSlug + ":" + date + ":" + String.format("%04d", sequence);
    }

    private static LocalDateTime randomTimestampInWindow(LocalDateTime now, int daysBack, Random random) {
        long minutesBack = random.nextLong(1, daysBack * 24L * 60L);
        return now.minusMinutes(minutesBack);
    }

    private static LocalDateTime randomTimestampBetween(LocalDateTime earliest, LocalDateTime latest, Random random) {
        long spanMinutes = ChronoUnit.MINUTES.between(earliest, latest);
        if (spanMinutes <= 0) {
            return earliest;
        }
        return earliest.plusMinutes(random.nextLong(0, spanMinutes));
    }

    private static LocalDateTime randomHealthBridgeTimestamp(LocalDateTime now, Random random) {
        for (int attempt = 0; attempt < 12; attempt++) {
            LocalDateTime candidate = randomTimestampInWindow(now, HISTORY_DAYS, random);
            DayOfWeek dayOfWeek = candidate.getDayOfWeek();
            if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
                if (random.nextDouble() > 0.30) {
                    continue;
                }
            }
            return candidate;
        }
        return randomTimestampInWindow(now, HISTORY_DAYS, random);
    }

    private static LocalDateTime randomRetailPilotTimestamp(LocalDateTime now, Random random) {
        if (random.nextDouble() < RETAIL_RECENT_SHARE) {
            return randomTimestampInWindow(now, RETAIL_RECENT_WINDOW_DAYS, random);
        }
        return randomTimestampInWindow(now, HISTORY_DAYS, random);
    }

    private static int randomResponseTime(Random random, int minMs, int maxMs) {
        return minMs + random.nextInt(maxMs - minMs + 1);
    }

    private static int pickWeighted(Random random, int[] values, double[] weights) {
        double roll = random.nextDouble();
        double cumulative = 0.0;
        for (int i = 0; i < values.length; i++) {
            cumulative += weights[i];
            if (roll < cumulative) {
                return values[i];
            }
        }
        return values[values.length - 1];
    }

    private static String errorCodeForStatus(int statusCode) {
        return switch (statusCode) {
            case 401, 403 -> "insufficient_scope";
            case 404 -> "route_not_found";
            case 429 -> "rate_limit_exceeded";
            case 500, 502 -> "upstream_error";
            default -> null;
        };
    }

    private ResolvedOrgContext resolveOrgContext(String orgSlug) {
        Organization organization = organizationRepository.findBySlug(orgSlug)
                .orElseThrow(() -> new IllegalStateException("Demo organization not found: " + orgSlug));
        return new ResolvedOrgContext(orgSlug, organization);
    }

    private ApiService requireService(ResolvedOrgContext context, String serviceSlug) {
        return apiServiceRepository
                .findByOrganizationIdAndSlug(context.organization().getId(), serviceSlug)
                .orElseThrow(() -> new IllegalStateException(
                        "Demo service not found: " + context.orgSlug() + "/" + serviceSlug
                ));
    }

    private ApiKey requireApiKey(ResolvedOrgContext context, String serviceSlug, String keyName) {
        ApiService service = requireService(context, serviceSlug);
        Specification<ApiKey> spec = ApiKeySpecification.forApiService(service.getId())
                .and(exactApiKeyName(keyName));
        return apiKeyRepository.findAll(spec).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Demo API key not found: " + context.orgSlug() + "/" + serviceSlug + "/" + keyName
                ));
    }

    private static Specification<ApiKey> exactApiKeyName(String name) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(criteriaBuilder.lower(root.get("name")), name.toLowerCase());
    }

    private record ResolvedOrgContext(String orgSlug, Organization organization) {
    }

    private record LogRow(
            UUID id,
            UUID organizationId,
            UUID apiServiceId,
            UUID apiConsumerId,
            UUID apiKeyId,
            String requestId,
            HttpMethod method,
            String path,
            String targetUrl,
            int statusCode,
            int responseTimeMs,
            boolean rateLimited,
            String clientIp,
            String userAgent,
            String errorCode,
            LocalDateTime createdAt
    ) {
    }
}
