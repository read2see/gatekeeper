package com.ga.gatekeeper.gateway;

import com.ga.gatekeeper.config.GatewayProperties;
import com.ga.gatekeeper.gateway.exception.UpstreamGatewayException;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.service.SecretEncryptionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.StreamingHttpOutputMessage;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.InputStream;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@Component
public class UpstreamProxyClient {

    public record ProxyResult(String targetUrl, int statusCode) {}

    private final GatewayProperties gatewayProperties;
    private final SecretEncryptionService secretEncryptionService;
    private final RestClient restClient;
    private final Set<String> hopByHopHeaders;

    public UpstreamProxyClient(
            GatewayProperties gatewayProperties,
            SecretEncryptionService secretEncryptionService
    ) {
        this.gatewayProperties = gatewayProperties;
        this.secretEncryptionService = secretEncryptionService;
        this.hopByHopHeaders = buildHopByHopHeaderSet(gatewayProperties.getHopByHopHeaders());
        this.restClient = buildRestClient(gatewayProperties);
    }

    public ProxyResult forward(
            HttpServletRequest inboundRequest,
            HttpServletResponse outboundResponse,
            ApiService apiService,
            String upstreamPath
    ) {
        String targetUrl = buildTargetUrl(apiService.getBaseUrl(), upstreamPath, inboundRequest.getQueryString());
        org.springframework.http.HttpMethod method =
                org.springframework.http.HttpMethod.valueOf(inboundRequest.getMethod());

        RestClient.RequestBodySpec requestSpec = restClient.method(method)
                .uri(URI.create(targetUrl))
                .headers(headers -> copyRequestHeaders(inboundRequest, apiService, headers));

        if (hasRequestBody(inboundRequest)) {
            requestSpec.body(streamRequestBody(inboundRequest));
        }

        int[] statusCode = new int[1];
        try {
            requestSpec.exchange((request, upstreamResponse) -> {
                copyUpstreamResponse(upstreamResponse, outboundResponse);
                statusCode[0] = upstreamResponse.getStatusCode().value();
                return null;
            });
        } catch (ResourceAccessException ex) {
            if (isTimeout(ex)) {
                throw UpstreamGatewayException.gatewayTimeout();
            }
            throw UpstreamGatewayException.badGateway();
        } catch (RuntimeException ex) {
            throw UpstreamGatewayException.badGateway();
        }

        return new ProxyResult(targetUrl, statusCode[0]);
    }

    private void copyUpstreamResponse(ClientHttpResponse upstreamResponse, HttpServletResponse outboundResponse)
            throws IOException {
        outboundResponse.setStatus(upstreamResponse.getStatusCode().value());
        upstreamResponse.getHeaders().forEach((name, values) -> {
            if (shouldSkipResponseHeader(name)) {
                return;
            }
            for (String value : values) {
                outboundResponse.addHeader(name, value);
            }
        });

        try (InputStream body = upstreamResponse.getBody()) {
            if (body != null) {
                body.transferTo(outboundResponse.getOutputStream());
            }
        }
    }

    private void copyRequestHeaders(
            HttpServletRequest inboundRequest,
            ApiService apiService,
            HttpHeaders outboundHeaders
    ) {
        Enumeration<String> headerNames = inboundRequest.getHeaderNames();
        while (headerNames.hasMoreElements()) {
            String name = headerNames.nextElement();
            if (shouldSkipRequestHeader(name, apiService.getInternalAuthHeaderName())) {
                continue;
            }
            Enumeration<String> values = inboundRequest.getHeaders(name);
            while (values.hasMoreElements()) {
                outboundHeaders.add(name, values.nextElement());
            }
        }

        injectInternalAuth(apiService, outboundHeaders);
    }

    private void injectInternalAuth(ApiService apiService, HttpHeaders outboundHeaders) {
        String headerName = apiService.getInternalAuthHeaderName();
        String encryptedSecret = apiService.getEncryptedInternalSecret();
        if (headerName == null || headerName.isBlank() || encryptedSecret == null || encryptedSecret.isBlank()) {
            return;
        }

        String secret = secretEncryptionService.decrypt(encryptedSecret);
        outboundHeaders.set(headerName, secret);
    }

    private boolean shouldSkipRequestHeader(String headerName, String internalAuthHeaderName) {
        if (headerName == null) {
            return true;
        }

        String normalized = headerName.toLowerCase(Locale.ROOT);
        if (hopByHopHeaders.contains(normalized)) {
            return true;
        }
        if ("cookie".equals(normalized)) {
            return true;
        }
        if (normalized.equals(gatewayProperties.getApiKeyHeader().toLowerCase(Locale.ROOT))) {
            return true;
        }
        if (internalAuthHeaderName != null
                && normalized.equals(internalAuthHeaderName.toLowerCase(Locale.ROOT))) {
            return true;
        }

        return false;
    }

    private boolean shouldSkipResponseHeader(String headerName) {
        if (headerName == null) {
            return true;
        }
        return hopByHopHeaders.contains(headerName.toLowerCase(Locale.ROOT));
    }

    private static boolean hasRequestBody(HttpServletRequest request) {
        long contentLength = request.getContentLengthLong();
        if (contentLength > 0) {
            return true;
        }

        String transferEncoding = request.getHeader(HttpHeaders.TRANSFER_ENCODING);
        return transferEncoding != null && transferEncoding.equalsIgnoreCase("chunked");
    }

    static String buildTargetUrl(String baseUrl, String upstreamPath, String queryString) {
        String normalizedBase = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String normalizedPath = upstreamPath.startsWith("/") ? upstreamPath : "/" + upstreamPath;
        String targetUrl = normalizedBase + normalizedPath;

        if (queryString != null && !queryString.isBlank()) {
            targetUrl += "?" + queryString;
        }

        return targetUrl;
    }

    private static StreamingHttpOutputMessage.Body streamRequestBody(HttpServletRequest inboundRequest) {
        return outputStream -> {
            try (InputStream in = inboundRequest.getInputStream()) {
                in.transferTo(outputStream);
            }
        };
    }

    private static RestClient buildRestClient(GatewayProperties gatewayProperties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(gatewayProperties.getUpstream().getConnectTimeout());
        requestFactory.setReadTimeout(gatewayProperties.getUpstream().getReadTimeout());

        return RestClient.builder()
                .requestFactory(requestFactory)
                .build();
    }

    private static Set<String> buildHopByHopHeaderSet(java.util.List<String> configuredHeaders) {
        Set<String> headers = new HashSet<>();
        if (configuredHeaders == null) {
            return headers;
        }
        for (String header : configuredHeaders) {
            if (header != null && !header.isBlank()) {
                headers.add(header.trim().toLowerCase(Locale.ROOT));
            }
        }
        return headers;
    }

    private static boolean isTimeout(ResourceAccessException ex) {
        Throwable cause = ex.getCause();
        while (cause != null) {
            if (cause instanceof SocketTimeoutException) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }
}
