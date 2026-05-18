package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.mapper.ApiKeyMapper;
import com.ga.gatekeeper.dto.request.apikey.CreateApiKeyRequest;
import com.ga.gatekeeper.dto.request.apikey.UpdateApiKeyScopesRequest;
import com.ga.gatekeeper.dto.request.apikey.UpdateApiKeyStatusRequest;
import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.apikey.ApiKeyResponse;
import com.ga.gatekeeper.dto.response.apikey.CreateApiKeyResponse;
import com.ga.gatekeeper.model.ApiKeyStatus;
import com.ga.gatekeeper.service.ApiKeyService;
import com.ga.gatekeeper.util.Responses;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/organizations/{organizationId}/services/{serviceId}/api-keys")
public class ApiKeyController {

    private final ApiKeyService apiKeyService;
    private final ApiKeyMapper apiKeyMapper;

    public ApiKeyController(ApiKeyService apiKeyService, ApiKeyMapper apiKeyMapper) {
        this.apiKeyService = apiKeyService;
        this.apiKeyMapper = apiKeyMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreateApiKeyResponse create(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @Valid @RequestBody CreateApiKeyRequest request
    ) {
        ApiKeyService.IssuedApiKey issued = apiKeyService.create(
                organizationId,
                serviceId,
                request.consumerId(),
                request.name(),
                request.scopes(),
                request.expiresAt()
        );
        return apiKeyMapper.toCreateApiKeyResponse(issued.apiKey(), issued.rawKey());
    }

    @GetMapping
    public ApiResponse<ListResponse<ApiKeyResponse>> list(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @RequestParam(required = false) UUID id,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) ApiKeyStatus status,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return Responses.ok(apiKeyService.list(
                organizationId,
                serviceId,
                pageable,
                id,
                consumerId,
                name,
                status,
                search
        ));
    }

    @GetMapping("/{keyId}")
    public ApiKeyResponse get(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID keyId
    ) {
        return apiKeyMapper.toApiKeyResponse(
                apiKeyService.get(organizationId, serviceId, keyId)
        );
    }

    @PatchMapping("/{keyId}/status")
    public ApiKeyResponse updateStatus(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID keyId,
            @Valid @RequestBody UpdateApiKeyStatusRequest request
    ) {
        return apiKeyMapper.toApiKeyResponse(apiKeyService.updateStatus(
                organizationId,
                serviceId,
                keyId,
                request.status()
        ));
    }

    @PatchMapping("/{keyId}/scopes")
    public ApiKeyResponse updateScopes(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID keyId,
            @Valid @RequestBody UpdateApiKeyScopesRequest request
    ) {
        return apiKeyMapper.toApiKeyResponse(apiKeyService.updateScopes(
                organizationId,
                serviceId,
                keyId,
                request.scopes()
        ));
    }

    @DeleteMapping("/{keyId}")
    public ApiKeyResponse delete(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID keyId
    ) {
        return apiKeyMapper.toApiKeyResponse(
                apiKeyService.revoke(organizationId, serviceId, keyId)
        );
    }
}
