package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.usagelog.PlatformUsageLogResponse;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.service.PlatformUsageLogService;
import com.ga.gatekeeper.util.Responses;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/usage-logs")
public class AdminUsageLogController {

    private final PlatformUsageLogService platformUsageLogService;

    public AdminUsageLogController(PlatformUsageLogService platformUsageLogService) {
        this.platformUsageLogService = platformUsageLogService;
    }

    @GetMapping
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.logs.view')")
    public ApiResponse<ListResponse<PlatformUsageLogResponse>> list(
            Authentication authentication,
            @RequestParam(required = false, name = "organization_id") UUID organizationId,
            @RequestParam(required = false, name = "service_id") UUID serviceId,
            @RequestParam(required = false, name = "consumer_id") UUID consumerId,
            @RequestParam(required = false, name = "api_key_id") UUID apiKeyId,
            @RequestParam(required = false, name = "status_code") Integer statusCode,
            @RequestParam(required = false, name = "rate_limited") Boolean rateLimited,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false, name = "error_code") String errorCode,
            @RequestParam(required = false, name = "created_from") LocalDateTime createdFrom,
            @RequestParam(required = false, name = "created_to") LocalDateTime createdTo,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return Responses.ok(platformUsageLogService.list(
                authentication,
                pageable,
                organizationId,
                serviceId,
                consumerId,
                apiKeyId,
                statusCode,
                rateLimited,
                method,
                errorCode,
                createdFrom,
                createdTo,
                search
        ));
    }

    @GetMapping("/{usageLogId}")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.logs.view')")
    public ApiResponse<PlatformUsageLogResponse> get(
            Authentication authentication,
            @PathVariable UUID usageLogId
    ) {
        return Responses.ok(platformUsageLogService.get(authentication, usageLogId));
    }
}
