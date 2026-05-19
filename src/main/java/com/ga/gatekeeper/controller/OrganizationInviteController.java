package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.mapper.MembershipMapper;
import com.ga.gatekeeper.dto.mapper.OrganizationInviteMapper;
import com.ga.gatekeeper.dto.request.invite.CreateOrganizationInviteRequest;
import com.ga.gatekeeper.dto.response.invite.OrganizationInviteResultResponse;
import com.ga.gatekeeper.service.OrganizationInviteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/organizations/{organizationId}/invites")
public class OrganizationInviteController {

    private final OrganizationInviteService organizationInviteService;
    private final OrganizationInviteMapper organizationInviteMapper;
    private final MembershipMapper membershipMapper;

    public OrganizationInviteController(
            OrganizationInviteService organizationInviteService,
            OrganizationInviteMapper organizationInviteMapper,
            MembershipMapper membershipMapper
    ) {
        this.organizationInviteService = organizationInviteService;
        this.organizationInviteMapper = organizationInviteMapper;
        this.membershipMapper = membershipMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrganizationInviteResultResponse create(
            @PathVariable UUID organizationId,
            @Valid @RequestBody CreateOrganizationInviteRequest request
    ) {
        return organizationInviteMapper.toResultResponse(
                organizationInviteService.create(organizationId, request.email(), request.roleCode()),
                membershipMapper
        );
    }
}
