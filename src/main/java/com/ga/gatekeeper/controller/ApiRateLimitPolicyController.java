package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.mapper.ApiRateLimitPolicyMapper;
import com.ga.gatekeeper.dto.request.ratelimit.CreateApiRateLimitPolicyRequest;
import com.ga.gatekeeper.dto.request.ratelimit.UpdateApiRateLimitPolicyRequest;
import com.ga.gatekeeper.dto.request.ratelimit.UpdateApiRateLimitPolicyStatusRequest;
import com.ga.gatekeeper.dto.response.ratelimit.ApiRateLimitPolicyResponse;
import com.ga.gatekeeper.service.ApiRateLimitPolicyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/organizations/{organizationId}/services/{serviceId}/api-keys/{apiKeyId}/rate-limit-policy")
public class ApiRateLimitPolicyController {

    private final ApiRateLimitPolicyService policyService;
    private final ApiRateLimitPolicyMapper policyMapper;

    public ApiRateLimitPolicyController(
            ApiRateLimitPolicyService policyService,
            ApiRateLimitPolicyMapper policyMapper
    ) {
        this.policyService = policyService;
        this.policyMapper = policyMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiRateLimitPolicyResponse create(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID apiKeyId,
            @Valid @RequestBody CreateApiRateLimitPolicyRequest request
    ) {
        return policyMapper.toApiRateLimitPolicyResponse(policyService.create(
                organizationId,
                serviceId,
                apiKeyId,
                request.requestLimit(),
                request.windowUnit(),
                request.windowSize()
        ));
    }

    @GetMapping
    public ApiRateLimitPolicyResponse get(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID apiKeyId
    ) {
        return policyMapper.toApiRateLimitPolicyResponse(
                policyService.get(organizationId, serviceId, apiKeyId)
        );
    }

    @PatchMapping
    public ApiRateLimitPolicyResponse update(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID apiKeyId,
            @Valid @RequestBody UpdateApiRateLimitPolicyRequest request
    ) {
        return policyMapper.toApiRateLimitPolicyResponse(policyService.update(
                organizationId,
                serviceId,
                apiKeyId,
                request.requestLimit(),
                request.windowUnit(),
                request.windowSize(),
                request.active()
        ));
    }

    @PatchMapping("/status")
    public ApiRateLimitPolicyResponse updateStatus(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID apiKeyId,
            @Valid @RequestBody UpdateApiRateLimitPolicyStatusRequest request
    ) {
        return policyMapper.toApiRateLimitPolicyResponse(policyService.updateStatus(
                organizationId,
                serviceId,
                apiKeyId,
                request.active()
        ));
    }

    @DeleteMapping
    public ApiRateLimitPolicyResponse delete(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID apiKeyId
    ) {
        return policyMapper.toApiRateLimitPolicyResponse(
                policyService.delete(organizationId, serviceId, apiKeyId)
        );
    }
}
