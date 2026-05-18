package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.admin.OrganizationAdminDetailResponse;
import com.ga.gatekeeper.dto.response.organization.OrganizationAdminResponse;
import com.ga.gatekeeper.dto.response.organization.OrganizationResponse;
import com.ga.gatekeeper.dto.response.organization.OrganizationSummaryResponse;
import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.service.OrganizationService.OrganizationWithRole;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface OrganizationMapper {

    @Mapping(target = "id", source = "organization.id")
    @Mapping(target = "name", source = "organization.name")
    @Mapping(target = "slug", source = "organization.slug")
    @Mapping(target = "status", source = "organization.status")
    @Mapping(target = "createdAt", source = "organization.createdAt")
    @Mapping(target = "updatedAt", source = "organization.updatedAt")
    @Mapping(target = "roleCode", source = "roleCode")
    OrganizationResponse toOrganizationResponse(OrganizationWithRole organizationWithRole);

    @Mapping(target = "id", source = "organization.id")
    @Mapping(target = "name", source = "organization.name")
    @Mapping(target = "slug", source = "organization.slug")
    @Mapping(target = "status", source = "organization.status")
    @Mapping(target = "roleCode", source = "roleCode")
    OrganizationSummaryResponse toOrganizationSummaryResponse(OrganizationWithRole organizationWithRole);

    List<OrganizationSummaryResponse> toOrganizationSummaryResponses(List<OrganizationWithRole> organizations);

    OrganizationAdminResponse toOrganizationAdminResponse(Organization organization);

    default OrganizationAdminDetailResponse toOrganizationAdminDetailResponse(
            Organization organization,
            long membershipCount,
            long apiConsumerCount,
            long apiServiceCount,
            long apiKeyCount
    ) {
        OrganizationAdminResponse base = toOrganizationAdminResponse(organization);
        return new OrganizationAdminDetailResponse(
                base.id(),
                base.name(),
                base.slug(),
                base.status(),
                base.createdAt(),
                base.updatedAt(),
                membershipCount,
                apiConsumerCount,
                apiServiceCount,
                apiKeyCount
        );
    }
}
