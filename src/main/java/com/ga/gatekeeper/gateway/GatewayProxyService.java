package com.ga.gatekeeper.gateway;

import com.ga.gatekeeper.config.GatewayProperties;
import com.ga.gatekeeper.gateway.exception.AccessDeniedGatewayException;
import com.ga.gatekeeper.gateway.exception.ConsumerInactiveGatewayException;
import com.ga.gatekeeper.gateway.exception.GatewayException;
import com.ga.gatekeeper.gateway.exception.InsufficientScopeGatewayException;
import com.ga.gatekeeper.gateway.exception.RouteNotFoundGatewayException;
import com.ga.gatekeeper.gateway.exception.ServiceNotFoundGatewayException;
import com.ga.gatekeeper.gateway.exception.ServiceUnavailableGatewayException;
import com.ga.gatekeeper.gateway.ratelimit.RateLimitEnforcer;
import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.OrganizationStatus;
import com.ga.gatekeeper.model.RouteRule;
import com.ga.gatekeeper.repository.ApiConsumerRepository;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.OrganizationRepository;
import com.ga.gatekeeper.security.ApiKeyAuthentication;
import com.ga.gatekeeper.service.ApiKeyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class GatewayProxyService {

    private final GatewayProperties gatewayProperties;
    private final OrganizationRepository organizationRepository;
    private final ApiServiceRepository apiServiceRepository;
    private final ApiConsumerRepository apiConsumerRepository;
    private final RouteMatcher routeMatcher;
    private final UpstreamProxyClient upstreamProxyClient;
    private final ApiKeyService apiKeyService;
    private final RateLimitEnforcer rateLimitEnforcer;
    private final UsageLogRecorder usageLogRecorder;

    public GatewayProxyService(
            GatewayProperties gatewayProperties,
            OrganizationRepository organizationRepository,
            ApiServiceRepository apiServiceRepository,
            ApiConsumerRepository apiConsumerRepository,
            RouteMatcher routeMatcher,
            UpstreamProxyClient upstreamProxyClient,
            ApiKeyService apiKeyService,
            RateLimitEnforcer rateLimitEnforcer,
            UsageLogRecorder usageLogRecorder
    ) {
        this.gatewayProperties = gatewayProperties;
        this.organizationRepository = organizationRepository;
        this.apiServiceRepository = apiServiceRepository;
        this.apiConsumerRepository = apiConsumerRepository;
        this.routeMatcher = routeMatcher;
        this.upstreamProxyClient = upstreamProxyClient;
        this.apiKeyService = apiKeyService;
        this.rateLimitEnforcer = rateLimitEnforcer;
        this.usageLogRecorder = usageLogRecorder;
    }

    public void proxy(
            HttpServletRequest request,
            HttpServletResponse response,
            String orgSlug,
            String serviceSlug
    ) {
        ApiKeyAuthentication authentication = requireApiKeyAuthentication();
        String upstreamPath = extractUpstreamPath(request, orgSlug, serviceSlug);
        UsageLogRecorder.Context logContext = usageLogRecorder.begin(authentication, request, upstreamPath);
        long startedAt = System.currentTimeMillis();

        try {
            verifyConsumerActive(authentication);
            ApiService apiService = resolveActiveService(orgSlug, serviceSlug);

            verifyKeyBelongsToService(authentication, apiService);

            logContext.setTargetUrl(UpstreamProxyClient.buildTargetUrl(
                    apiService.getBaseUrl(),
                    upstreamPath,
                    request.getQueryString()
            ));

            HttpMethod requestMethod = HttpMethod.valueOf(request.getMethod());

            RouteRule matchedRule = routeMatcher
                    .match(apiService.getId(), requestMethod, upstreamPath)
                    .orElseThrow(RouteNotFoundGatewayException::new);

            verifyScope(authentication, matchedRule.getRequiredScope());

            rateLimitEnforcer.enforce((UUID) authentication.getPrincipal());

            UpstreamProxyClient.ProxyResult result = upstreamProxyClient.forward(
                    request,
                    response,
                    apiService,
                    upstreamPath
            );
            usageLogRecorder.recordSuccess(logContext, result, elapsedMs(startedAt));
            apiKeyService.recordUsage(authentication.getPrincipal());
        } catch (GatewayException ex) {
            usageLogRecorder.recordFailure(logContext, ex, elapsedMs(startedAt), logContext.targetUrl());
            throw ex;
        }
    }

    private static int elapsedMs(long startedAt) {
        return (int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - startedAt);
    }

    private ApiKeyAuthentication requireApiKeyAuthentication() {
        var contextAuthentication = SecurityContextHolder.getContext().getAuthentication();
        if (contextAuthentication instanceof ApiKeyAuthentication apiKeyAuthentication) {
            return apiKeyAuthentication;
        }
        throw new AccessDeniedGatewayException();
    }

    private ApiService resolveActiveService(String orgSlug, String serviceSlug) {
        Organization organization = organizationRepository.findBySlug(orgSlug)
                .filter(org -> org.getStatus() == OrganizationStatus.ACTIVE)
                .orElseThrow(ServiceNotFoundGatewayException::new);

        ApiService apiService = apiServiceRepository
                .findByOrganizationIdAndSlug(organization.getId(), serviceSlug)
                .orElseThrow(ServiceNotFoundGatewayException::new);

        if (apiService.getStatus() == ApiServiceStatus.ARCHIVED) {
            throw new ServiceNotFoundGatewayException();
        }
        if (apiService.getStatus() != ApiServiceStatus.ACTIVE) {
            throw new ServiceUnavailableGatewayException();
        }

        return apiService;
    }

    private void verifyConsumerActive(ApiKeyAuthentication authentication) {
        ApiConsumer apiConsumer = apiConsumerRepository
                .findByIdAndOrganizationId(authentication.getApiConsumerId(), authentication.getOrganizationId())
                .orElseThrow(AccessDeniedGatewayException::new);

        if (apiConsumer.getStatus() != ApiConsumerStatus.ACTIVE) {
            throw new ConsumerInactiveGatewayException();
        }
    }

    private static void verifyKeyBelongsToService(ApiKeyAuthentication authentication, ApiService apiService) {
        UUID organizationId = apiService.getOrganization().getId();
        if (!authentication.getOrganizationId().equals(organizationId)
                || !authentication.getApiServiceId().equals(apiService.getId())) {
            throw new AccessDeniedGatewayException();
        }
    }

    private static void verifyScope(ApiKeyAuthentication authentication, String requiredScope) {
        if (!authentication.getScopes().contains(requiredScope)) {
            throw new InsufficientScopeGatewayException(requiredScope);
        }
    }

    private String extractUpstreamPath(HttpServletRequest request, String orgSlug, String serviceSlug) {
        String prefix = gatewayProperties.normalizedBasePath()
                + "/" + orgSlug + "/" + serviceSlug;
        String requestUri = request.getRequestURI();
        String contextPath = Optional.ofNullable(request.getContextPath()).orElse("");

        if (contextPath != null && !contextPath.isBlank() && requestUri.startsWith(contextPath)) {
            requestUri = requestUri.substring(contextPath.length());
        }

        if (!requestUri.startsWith(prefix)) {
            return "/";
        }

        String upstreamPath = requestUri.substring(prefix.length());
        if (upstreamPath.isEmpty()) {
            return "/";
        }
        return upstreamPath.startsWith("/") ? upstreamPath : "/" + upstreamPath;
    }
}
