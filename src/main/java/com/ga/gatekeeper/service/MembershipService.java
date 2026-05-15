package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.MembershipMapper;
import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.organization.MembershipResponse;
import com.ga.gatekeeper.exception.MembershipNotFoundException;
import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.repository.MembershipRepository;
import com.ga.gatekeeper.specification.MembershipSpecification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class MembershipService {

    private final OrgAuthorizationService orgAuthorizationService;
    private final MembershipRepository membershipRepository;
    private final MembershipMapper membershipMapper;

    public MembershipService(
            OrgAuthorizationService orgAuthorizationService,
            MembershipRepository membershipRepository,
            MembershipMapper membershipMapper
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.membershipRepository = membershipRepository;
        this.membershipMapper = membershipMapper;
    }

    public ListResponse<MembershipResponse> list(
            UUID organizationId,
            Pageable pageable,
            UUID id,
            MembershipStatus status,
            String roleCode,
            String email,
            String fullName,
            String search
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_VIEW);

        Specification<Membership> spec = MembershipSpecification.forOrganization(organizationId)
                .and(MembershipSpecification.withSearchCriteria(
                        id,
                        null,
                        status,
                        null,
                        roleCode,
                        email,
                        fullName,
                        null,
                        null
                ))
                .and(MembershipSpecification.withGeneralSearchForOrganizationMembers(search));

        Page<Membership> page = membershipRepository.findAll(spec, pageable);
        List<MembershipResponse> items = page.getContent().stream()
                .map(membershipMapper::toMembershipResponse)
                .toList();

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public Membership get(UUID organizationId, UUID membershipId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_MEMBERS_VIEW);

        Membership membership = membershipRepository.findByIdAndOrganizationId(membershipId, organizationId)
                .orElseThrow(MembershipNotFoundException::new);

        if (membership.getStatus() == MembershipStatus.REMOVED) {
            throw new MembershipNotFoundException();
        }

        return membership;
    }
}
