package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.mapper.OrganizationMapper;
import com.ga.gatekeeper.dto.request.organization.CreateOrganizationRequest;
import com.ga.gatekeeper.dto.request.organization.UpdateOrganizationRequest;
import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.organization.OrganizationResponse;
import com.ga.gatekeeper.dto.response.organization.OrganizationSummaryResponse;
import com.ga.gatekeeper.model.OrganizationStatus;
import com.ga.gatekeeper.service.OrganizationService;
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
@RequestMapping("/api/organizations")
public class OrganizationController {

    private final OrganizationService organizationService;
    private final OrganizationMapper organizationMapper;

    public OrganizationController(
            OrganizationService organizationService,
            OrganizationMapper organizationMapper
    ) {
        this.organizationService = organizationService;
        this.organizationMapper = organizationMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizationResponse create(@Valid @RequestBody CreateOrganizationRequest request) {
        return organizationMapper.toOrganizationResponse(
                organizationService.create(request.name(), request.slug())
        );
    }

    @GetMapping
    public ApiResponse<ListResponse<OrganizationSummaryResponse>> list(
            @RequestParam(required = false) UUID id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String slug,
            @RequestParam(required = false) OrganizationStatus status,
            @RequestParam(name = "role_code", required = false) String roleCode,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return Responses.ok(organizationService.listForCurrentUser(
                pageable, id, name, slug, status, roleCode, search
        ));
    }

    @GetMapping("/{organizationId}")
    public OrganizationResponse get(@PathVariable UUID organizationId) {
        return organizationMapper.toOrganizationResponse(
                organizationService.get(organizationId)
        );
    }

    @PatchMapping("/{organizationId}")
    public OrganizationResponse update(
            @PathVariable UUID organizationId,
            @Valid @RequestBody UpdateOrganizationRequest request
    ) {
        return organizationMapper.toOrganizationResponse(
                organizationService.update(organizationId, request.name(), request.slug())
        );
    }

    @DeleteMapping("/{organizationId}")
    public OrganizationResponse delete(@PathVariable UUID organizationId) {
        return organizationMapper.toOrganizationResponse(
                organizationService.delete(organizationId)
        );
    }
}
