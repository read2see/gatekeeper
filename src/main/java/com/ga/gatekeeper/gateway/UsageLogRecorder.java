package com.ga.gatekeeper.gateway;

import com.ga.gatekeeper.gateway.exception.GatewayException;
import com.ga.gatekeeper.gateway.exception.RateLimitExceededGatewayException;
import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.UsageLog;
import com.ga.gatekeeper.security.ApiKeyAuthentication;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class UsageLogRecorder {

    private static final Logger log = LoggerFactory.getLogger(UsageLogRecorder.class);

    static final String REQUEST_ID_HEADER = "X-Request-Id";
    static final String FORWARDED_FOR_HEADER = "X-Forwarded-For";

    private final UsageLogPersistence usageLogPersistence;

    public UsageLogRecorder(UsageLogPersistence usageLogPersistence) {
        this.usageLogPersistence = usageLogPersistence;
    }

    public Context begin(ApiKeyAuthentication auth, HttpServletRequest request, String upstreamPath) {
        return new Context(
                auth.getOrganizationId(),
                auth.getApiServiceId(),
                auth.getApiConsumerId(),
                (UUID) auth.getPrincipal(),
                resolveRequestId(request),
                HttpMethod.valueOf(request.getMethod()),
                upstreamPath,
                resolveClientIp(request),
                request.getHeader("User-Agent")
        );
    }

    public void recordSuccess(Context context, UpstreamProxyClient.ProxyResult result, int responseTimeMs) {
        complete(context, result.statusCode(), responseTimeMs, false, null, result.targetUrl());
    }

    public void recordFailure(Context context, GatewayException ex, int responseTimeMs, String targetUrlOrNull) {
        complete(
                context,
                ex.getHttpStatus(),
                responseTimeMs,
                ex instanceof RateLimitExceededGatewayException,
                ex.getCode(),
                targetUrlOrNull
        );
    }

    private void complete(
            Context context,
            int statusCode,
            int responseTimeMs,
            boolean rateLimited,
            String errorCode,
            String targetUrl
    ) {
        UsageLog usageLog = new UsageLog();
        usageLog.setOrganization(organizationRef(context.organizationId()));
        usageLog.setApiService(apiServiceRef(context.apiServiceId()));
        usageLog.setApiConsumer(apiConsumerRef(context.apiConsumerId()));
        usageLog.setApiKey(apiKeyRef(context.apiKeyId()));
        usageLog.setRequestId(context.requestId());
        usageLog.setMethod(context.method());
        usageLog.setPath(context.path());
        usageLog.setTargetUrl(targetUrl);
        usageLog.setStatusCode(statusCode);
        usageLog.setResponseTimeMs(responseTimeMs);
        usageLog.setRateLimited(rateLimited);
        usageLog.setClientIp(context.clientIp());
        usageLog.setUserAgent(context.userAgent());
        usageLog.setErrorCode(errorCode);

        try {
            usageLogPersistence.save(usageLog);
        } catch (RuntimeException ex) {
            log.warn("Failed to persist usage log for request {}", context.requestId(), ex);
        }
    }

    private static String resolveRequestId(HttpServletRequest request) {
        String requestId = request.getHeader(REQUEST_ID_HEADER);
        if (requestId != null && !requestId.isBlank()) {
            return requestId.trim();
        }
        return UUID.randomUUID().toString();
    }

    private static String resolveClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader(FORWARDED_FOR_HEADER);
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            int commaIndex = forwardedFor.indexOf(',');
            if (commaIndex >= 0) {
                return forwardedFor.substring(0, commaIndex).trim();
            }
            return forwardedFor.trim();
        }
        return request.getRemoteAddr();
    }

    private static Organization organizationRef(UUID id) {
        Organization organization = new Organization();
        organization.setId(id);
        return organization;
    }

    private static ApiService apiServiceRef(UUID id) {
        ApiService apiService = new ApiService();
        apiService.setId(id);
        return apiService;
    }

    private static ApiConsumer apiConsumerRef(UUID id) {
        ApiConsumer apiConsumer = new ApiConsumer();
        apiConsumer.setId(id);
        return apiConsumer;
    }

    private static ApiKey apiKeyRef(UUID id) {
        ApiKey apiKey = new ApiKey();
        apiKey.setId(id);
        return apiKey;
    }

    public static final class Context {

        private final UUID organizationId;
        private final UUID apiServiceId;
        private final UUID apiConsumerId;
        private final UUID apiKeyId;
        private final String requestId;
        private final HttpMethod method;
        private final String path;
        private final String clientIp;
        private final String userAgent;
        private String targetUrl;

        Context(
                UUID organizationId,
                UUID apiServiceId,
                UUID apiConsumerId,
                UUID apiKeyId,
                String requestId,
                HttpMethod method,
                String path,
                String clientIp,
                String userAgent
        ) {
            this.organizationId = organizationId;
            this.apiServiceId = apiServiceId;
            this.apiConsumerId = apiConsumerId;
            this.apiKeyId = apiKeyId;
            this.requestId = requestId;
            this.method = method;
            this.path = path;
            this.clientIp = clientIp;
            this.userAgent = userAgent;
        }

        public void setTargetUrl(String targetUrl) {
            this.targetUrl = targetUrl;
        }

        public String targetUrl() {
            return targetUrl;
        }

        UUID organizationId() {
            return organizationId;
        }

        UUID apiServiceId() {
            return apiServiceId;
        }

        UUID apiConsumerId() {
            return apiConsumerId;
        }

        UUID apiKeyId() {
            return apiKeyId;
        }

        String requestId() {
            return requestId;
        }

        HttpMethod method() {
            return method;
        }

        String path() {
            return path;
        }

        String clientIp() {
            return clientIp;
        }

        String userAgent() {
            return userAgent;
        }
    }
}
