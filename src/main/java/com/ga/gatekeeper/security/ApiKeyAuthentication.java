package com.ga.gatekeeper.security;

import com.ga.gatekeeper.model.ApiKey;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class ApiKeyAuthentication extends AbstractAuthenticationToken {

    private final UUID apiKeyId;
    private final UUID organizationId;
    private final UUID apiServiceId;
    private final UUID apiConsumerId;
    private final Set<String> scopes;

    public ApiKeyAuthentication(ApiKey apiKey) {
        super(Set.of(new SimpleGrantedAuthority("ROLE_API_KEY")));
        this.apiKeyId = apiKey.getId();
        this.organizationId = apiKey.getOrganization().getId();
        this.apiServiceId = apiKey.getApiService().getId();
        this.apiConsumerId = apiKey.getApiConsumer().getId();
        this.scopes = parseScopes(apiKey.getScopes());
        setAuthenticated(true);
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return apiKeyId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getApiServiceId() {
        return apiServiceId;
    }

    public UUID getApiConsumerId() {
        return apiConsumerId;
    }

    public Set<String> getScopes() {
        return scopes;
    }

    private static Set<String> parseScopes(String scopesCsv) {
        if (scopesCsv == null || scopesCsv.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(scopesCsv.split(","))
                .map(String::trim)
                .filter(scope -> !scope.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
