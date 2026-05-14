package com.ga.gatekeeper.security;

import com.ga.gatekeeper.config.GatewayProperties;
import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.service.ApiKeyService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    private final GatewayProperties gatewayProperties;
    private final ApiKeyService apiKeyService;

    public ApiKeyAuthenticationFilter(GatewayProperties gatewayProperties, ApiKeyService apiKeyService) {
        this.gatewayProperties = gatewayProperties;
        this.apiKeyService = apiKeyService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !gatewayProperties.matchesRequestPath(request.getServletPath(), request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        String rawKey = request.getHeader(gatewayProperties.getApiKeyHeader());
        if (rawKey != null && !rawKey.isBlank()) {
            apiKeyService.authenticate(rawKey.trim()).ifPresent(apiKey ->
                    SecurityContextHolder.getContext().setAuthentication(toAuthentication(apiKey))
            );
        }

        filterChain.doFilter(request, response);
    }

    private static ApiKeyAuthentication toAuthentication(ApiKey apiKey) {
        return new ApiKeyAuthentication(apiKey);
    }
}
