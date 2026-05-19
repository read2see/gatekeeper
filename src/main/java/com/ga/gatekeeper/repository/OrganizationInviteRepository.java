package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.OrganizationInvite;
import com.ga.gatekeeper.model.OrganizationInviteStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OrganizationInviteRepository extends JpaRepository<OrganizationInvite, UUID> {

    Optional<OrganizationInvite> findByTokenHashAndStatus(String tokenHash, OrganizationInviteStatus status);

    Optional<OrganizationInvite> findByOrganizationIdAndEmailAndStatus(
            UUID organizationId,
            String email,
            OrganizationInviteStatus status
    );

    void deleteByOrganizationIdAndEmailAndStatus(
            UUID organizationId,
            String email,
            OrganizationInviteStatus status
    );
}
