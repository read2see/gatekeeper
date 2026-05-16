package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.organization.OrganizationAdminResponse;
import com.ga.gatekeeper.model.OrganizationStatus;
import com.ga.gatekeeper.service.OrganizationService;
import com.ga.gatekeeper.util.Responses;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final OrganizationService organizationService;

    public AdminController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @GetMapping("/health")
    @PreAuthorize("hasRole('PLATFORM_ADMIN')")
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/organizations")
    @PreAuthorize("@permissionService.hasPlatformPermission(authentication, 'platform.organizations.view')")
    public ApiResponse<ListResponse<OrganizationAdminResponse>> listOrganizations(
            @RequestParam(required = false) UUID id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String slug,
            @RequestParam(required = false) OrganizationStatus status,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return Responses.ok(organizationService.listAllForAdmin(
                pageable, id, name, slug, status, search
        ));
    }
}
