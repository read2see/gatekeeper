package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipRepository extends JpaRepository<Membership, UUID>, JpaSpecificationExecutor<Membership> {

    Optional<Membership> findByUserIdAndOrganizationId(
            UUID userId,
            UUID organizationId
    );

    Optional<Membership> findByUserIdAndOrganizationIdAndStatus(
            UUID userId,
            UUID organizationId,
            MembershipStatus status
    );

    long countByOrganizationIdAndRole_CodeAndStatus(
            UUID organizationId,
            String roleCode,
            MembershipStatus status
    );

    @Query("""
                SELECT membership FROM Membership membership
                JOIN FETCH membership.organization
                JOIN FETCH membership.role
                WHERE membership.user.id = :userId
                AND membership.status = :status
            """)
    List<Membership> findByUserIdAndStatus(
            @Param("userId") UUID userId,
            @Param("status") MembershipStatus status
    );

    @Query("""
                SELECT membership FROM Membership membership
                JOIN FETCH membership.user
                JOIN FETCH membership.role
                WHERE membership.organization.id = :organizationId
                AND membership.status <> :excludedStatus
            """)
    List<Membership> findByOrganizationIdAndStatusNot(
            @Param("organizationId") UUID organizationId,
            @Param("excludedStatus") MembershipStatus excludedStatus
    );

    @Query("""
                SELECT membership FROM Membership membership
                JOIN FETCH membership.user
                JOIN FETCH membership.role
                WHERE membership.id = :membershipId
                AND membership.organization.id = :organizationId
            """)
    Optional<Membership> findByIdAndOrganizationId(
            @Param("membershipId") UUID membershipId,
            @Param("organizationId") UUID organizationId
    );

    @Query("""
                SELECT membership FROM Membership membership
                JOIN FETCH membership.organization
                JOIN FETCH membership.role
                WHERE membership.user.id = :userId
            """)
    List<Membership> findByUserId(@Param("userId") UUID userId);

    long countByOrganizationIdAndStatusNot(UUID organizationId, MembershipStatus status);

    void deleteByOrganizationId(UUID organizationId);
}
