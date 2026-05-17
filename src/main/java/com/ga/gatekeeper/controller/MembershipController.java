package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.mapper.MembershipMapper;
import com.ga.gatekeeper.dto.request.membership.CreateMembershipRequest;
import com.ga.gatekeeper.dto.request.membership.UpdateMembershipRoleRequest;
import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.organization.MembershipResponse;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.service.MembershipService;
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
@RequestMapping("/api/organizations/{organizationId}/memberships")
public class MembershipController {

    private final MembershipService membershipService;
    private final MembershipMapper membershipMapper;

    public MembershipController(MembershipService membershipService, MembershipMapper membershipMapper) {
        this.membershipService = membershipService;
        this.membershipMapper = membershipMapper;
    }

    @GetMapping
    public ApiResponse<ListResponse<MembershipResponse>> list(
            @PathVariable UUID organizationId,
            @RequestParam(required = false) UUID id,
            @RequestParam(required = false) MembershipStatus status,
            @RequestParam(name = "role_code", required = false) String roleCode,
            @RequestParam(required = false) String email,
            @RequestParam(name = "full_name", required = false) String fullName,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return Responses.ok(membershipService.list(
                organizationId, pageable, id, status, roleCode, email, fullName, search
        ));
    }

    @GetMapping("/{membershipId}")
    public MembershipResponse get(
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId
    ) {
        return membershipMapper.toMembershipResponse(membershipService.get(organizationId, membershipId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MembershipResponse add(
            @PathVariable UUID organizationId,
            @Valid @RequestBody CreateMembershipRequest request
    ) {
        return membershipMapper.toMembershipResponse(membershipService.add(
                organizationId,
                request.userId(),
                request.email(),
                request.roleCode()
        ));
    }

    @DeleteMapping("/{membershipId}")
    public MembershipResponse remove(
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId
    ) {
        return membershipMapper.toMembershipResponse(membershipService.remove(organizationId, membershipId));
    }

    @PatchMapping("/{membershipId}/role")
    public MembershipResponse updateRole(
            @PathVariable UUID organizationId,
            @PathVariable UUID membershipId,
            @Valid @RequestBody UpdateMembershipRoleRequest request
    ) {
        return membershipMapper.toMembershipResponse(membershipService.updateRole(
                organizationId,
                membershipId,
                request.roleCode()
        ));
    }
}
