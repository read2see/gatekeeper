package com.ga.gatekeeper.gateway;

import com.ga.gatekeeper.gateway.exception.InsufficientScopeGatewayException;
import com.ga.gatekeeper.gateway.exception.RouteNotFoundGatewayException;
import com.ga.gatekeeper.gateway.exception.RateLimitExceededGatewayException;
import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.UsageLog;
import com.ga.gatekeeper.security.ApiKeyAuthentication;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsageLogRecorderTest {

    @Mock
    private UsageLogPersistence usageLogPersistence;

    @Mock
    private HttpServletRequest request;

    private UsageLogRecorder usageLogRecorder;
    private ApiKeyAuthentication authentication;
    private UUID organizationId;
    private UUID serviceId;
    private UUID consumerId;
    private UUID apiKeyId;

    @BeforeEach
    void setUp() {
        usageLogRecorder = new UsageLogRecorder(usageLogPersistence);

        organizationId = UUID.randomUUID();
        serviceId = UUID.randomUUID();
        consumerId = UUID.randomUUID();
        apiKeyId = UUID.randomUUID();

        authentication = new ApiKeyAuthentication(buildApiKey());
    }

    @Test
    @DisplayName("Should capture request metadata when beginning a log context")
    void shouldCaptureRequestMetadataOnBegin() {
        when(request.getMethod()).thenReturn("GET");
        when(request.getHeader(UsageLogRecorder.REQUEST_ID_HEADER)).thenReturn("  req-123  ");
        when(request.getHeader(UsageLogRecorder.FORWARDED_FOR_HEADER)).thenReturn("203.0.113.1, 198.51.100.2");
        when(request.getHeader("User-Agent")).thenReturn("JUnit-Agent");

        UsageLogRecorder.Context context = usageLogRecorder.begin(authentication, request, "/v1/items");

        assertThat(context.requestId()).isEqualTo("req-123");
        assertThat(context.method()).isEqualTo(HttpMethod.GET);
        assertThat(context.path()).isEqualTo("/v1/items");
        assertThat(context.clientIp()).isEqualTo("203.0.113.1");
        assertThat(context.userAgent()).isEqualTo("JUnit-Agent");
    }

    @Test
    @DisplayName("Should fall back to remote address when forwarded header is absent")
    void shouldFallBackToRemoteAddressWhenForwardedHeaderMissing() {
        when(request.getMethod()).thenReturn("POST");
        when(request.getHeader(UsageLogRecorder.REQUEST_ID_HEADER)).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");

        UsageLogRecorder.Context context = usageLogRecorder.begin(authentication, request, "/v1/items");

        assertThat(context.requestId()).isNotBlank();
        assertThat(context.clientIp()).isEqualTo("127.0.0.1");
    }

    @Test
    @DisplayName("Should persist success outcome with upstream metadata")
    void shouldPersistSuccessOutcome() {
        UsageLogRecorder.Context context = usageLogRecorder.begin(authentication, stubRequest(), "/v1/items");

        usageLogRecorder.recordSuccess(
                context,
                new UpstreamProxyClient.ProxyResult("http://upstream/v1/items", 201),
                42
        );

        UsageLog saved = captureSavedLog();
        assertThat(saved.getStatusCode()).isEqualTo(201);
        assertThat(saved.getResponseTimeMs()).isEqualTo(42);
        assertThat(saved.isRateLimited()).isFalse();
        assertThat(saved.getErrorCode()).isNull();
        assertThat(saved.getTargetUrl()).isEqualTo("http://upstream/v1/items");
        assertThat(saved.getOrganization().getId()).isEqualTo(organizationId);
        assertThat(saved.getApiService().getId()).isEqualTo(serviceId);
        assertThat(saved.getApiConsumer().getId()).isEqualTo(consumerId);
        assertThat(saved.getApiKey().getId()).isEqualTo(apiKeyId);
    }

    @Test
    @DisplayName("Should map gateway exception codes on failure")
    void shouldMapGatewayExceptionCodesOnFailure() {
        UsageLogRecorder.Context context = usageLogRecorder.begin(authentication, stubRequest(), "/v1/items");
        context.setTargetUrl("http://upstream/v1/items");

        usageLogRecorder.recordFailure(
                context,
                new InsufficientScopeGatewayException("transactions.read"),
                18,
                context.targetUrl()
        );

        UsageLog saved = captureSavedLog();
        assertThat(saved.getStatusCode()).isEqualTo(403);
        assertThat(saved.getErrorCode()).isEqualTo("insufficient_scope");
        assertThat(saved.isRateLimited()).isFalse();
        assertThat(saved.getTargetUrl()).isEqualTo("http://upstream/v1/items");
    }

    @Test
    @DisplayName("Should mark rate-limited failures")
    void shouldMarkRateLimitedFailures() {
        UsageLogRecorder.Context context = usageLogRecorder.begin(authentication, stubRequest(), "/v1/items");

        usageLogRecorder.recordFailure(
                context,
                new RateLimitExceededGatewayException(30),
                5,
                null
        );

        UsageLog saved = captureSavedLog();
        assertThat(saved.getStatusCode()).isEqualTo(429);
        assertThat(saved.getErrorCode()).isEqualTo("rate_limit_exceeded");
        assertThat(saved.isRateLimited()).isTrue();
        assertThat(saved.getTargetUrl()).isNull();
    }

    @Test
    @DisplayName("Should map route-not-found failures")
    void shouldMapRouteNotFoundFailures() {
        UsageLogRecorder.Context context = usageLogRecorder.begin(authentication, stubRequest(), "/v1/unknown");

        usageLogRecorder.recordFailure(context, new RouteNotFoundGatewayException(), 7, null);

        UsageLog saved = captureSavedLog();
        assertThat(saved.getStatusCode()).isEqualTo(404);
        assertThat(saved.getErrorCode()).isEqualTo("route_not_found");
    }

    @Test
    @DisplayName("Should swallow persistence failures without propagating")
    void shouldSwallowPersistenceFailures() {
        UsageLogRecorder.Context context = usageLogRecorder.begin(authentication, stubRequest(), "/v1/items");
        doThrow(new RuntimeException("db unavailable")).when(usageLogPersistence).save(org.mockito.ArgumentMatchers.any());

        assertThatCode(() -> usageLogRecorder.recordSuccess(
                context,
                new UpstreamProxyClient.ProxyResult("http://upstream/v1/items", 200),
                10
        )).doesNotThrowAnyException();
    }

    private HttpServletRequest stubRequest() {
        when(request.getMethod()).thenReturn("GET");
        when(request.getHeader(UsageLogRecorder.REQUEST_ID_HEADER)).thenReturn("req-abc");
        when(request.getHeader(UsageLogRecorder.FORWARDED_FOR_HEADER)).thenReturn(null);
        when(request.getRemoteAddr()).thenReturn("10.0.0.5");
        when(request.getHeader("User-Agent")).thenReturn("JUnit");
        return request;
    }

    private UsageLog captureSavedLog() {
        ArgumentCaptor<UsageLog> captor = ArgumentCaptor.forClass(UsageLog.class);
        verify(usageLogPersistence).save(captor.capture());
        return captor.getValue();
    }

    private ApiKey buildApiKey() {
        Organization organization = new Organization();
        organization.setId(organizationId);

        ApiService apiService = new ApiService();
        apiService.setId(serviceId);
        apiService.setOrganization(organization);

        ApiConsumer apiConsumer = new ApiConsumer();
        apiConsumer.setId(consumerId);
        apiConsumer.setOrganization(organization);

        ApiKey apiKey = new ApiKey();
        apiKey.setId(apiKeyId);
        apiKey.setOrganization(organization);
        apiKey.setApiService(apiService);
        apiKey.setApiConsumer(apiConsumer);
        apiKey.setScopes("transactions.read");
        return apiKey;
    }
}
