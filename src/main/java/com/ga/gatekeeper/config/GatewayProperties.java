package com.ga.gatekeeper.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "app.gateway")
public class GatewayProperties {

    private String basePath = "/gateway";
    private String apiKeyHeader = "X-Api-Key";
    private Upstream upstream = new Upstream();
    private List<String> hopByHopHeaders = new ArrayList<>(List.of(
            "connection",
            "keep-alive",
            "transfer-encoding",
            "te",
            "trailer",
            "upgrade",
            "host",
            "content-length"
    ));

    public String getBasePath() {
        return basePath;
    }

    public void setBasePath(String basePath) {
        this.basePath = basePath;
    }

    public String getApiKeyHeader() {
        return apiKeyHeader;
    }

    public void setApiKeyHeader(String apiKeyHeader) {
        this.apiKeyHeader = apiKeyHeader;
    }

    public Upstream getUpstream() {
        return upstream;
    }

    public void setUpstream(Upstream upstream) {
        this.upstream = upstream;
    }

    public List<String> getHopByHopHeaders() {
        return hopByHopHeaders;
    }

    public void setHopByHopHeaders(List<String> hopByHopHeaders) {
        this.hopByHopHeaders = hopByHopHeaders;
    }

    public String normalizedBasePath() {
        if (basePath == null || basePath.isBlank()) {
            return "/gateway";
        }
        return basePath.startsWith("/") ? basePath : "/" + basePath;
    }

    public String gatewayPathPattern() {
        return normalizedBasePath() + "/**";
    }

    public boolean matchesRequestPath(String servletPath, String requestUri) {
        String path = servletPath != null && !servletPath.isBlank() ? servletPath : requestUri;
        if (path == null || path.isBlank()) {
            return false;
        }
        String base = normalizedBasePath();
        return path.equals(base) || path.startsWith(base + "/");
    }

    public static class Upstream {

        private Duration connectTimeout = Duration.ofSeconds(5);
        private Duration readTimeout = Duration.ofSeconds(30);

        public Duration getConnectTimeout() {
            return connectTimeout;
        }

        public void setConnectTimeout(Duration connectTimeout) {
            this.connectTimeout = connectTimeout;
        }

        public Duration getReadTimeout() {
            return readTimeout;
        }

        public void setReadTimeout(Duration readTimeout) {
            this.readTimeout = readTimeout;
        }
    }
}
