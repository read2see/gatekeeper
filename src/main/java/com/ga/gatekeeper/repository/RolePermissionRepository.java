package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.RolePermission;
import com.ga.gatekeeper.model.RolePermissionId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Set;
import java.util.UUID;

public interface RolePermissionRepository extends JpaRepository<RolePermission, RolePermissionId> {

    @Query("""
                SELECT CASE WHEN COUNT(rp) > 0 THEN true ELSE false END
                FROM RolePermission rp
                WHERE rp.id.roleId = :roleId
                AND rp.id.permissionId = :permissionId
            """)
    boolean existsByRoleIdAndPermissionId(
            @Param("roleId") UUID roleId,
            @Param("permissionId") UUID permissionId
    );

    @Query("""
                SELECT CASE WHEN COUNT(upr) > 0 THEN true ELSE false END
                FROM UserPlatformRole upr
                JOIN RolePermission rp ON rp.role = upr.role
                JOIN rp.permission p
                WHERE upr.user.id = :userId
                AND upr.role.scopeType = com.ga.gatekeeper.model.ScopeType.PLATFORM
                AND p.code = :permissionCode
            """)
    boolean existsByUserIdAndPermissionCode(
            @Param("userId") UUID userId,
            @Param("permissionCode") String permissionCode
    );

    @Query("""
                SELECT CASE WHEN COUNT(m) > 0 THEN true ELSE false END
                FROM Membership m
                JOIN RolePermission rp ON rp.role = m.role
                JOIN rp.permission p
                WHERE m.user.id = :userId
                AND m.organization.id = :organizationId
                AND m.status = com.ga.gatekeeper.model.MembershipStatus.ACTIVE
                AND m.role.scopeType = com.ga.gatekeeper.model.ScopeType.ORGANIZATION
                AND p.code = :permissionCode
            """)
    boolean existsByUserIdAndOrganizationIdAndPermissionCode(
            @Param("userId") UUID userId,
            @Param("organizationId") UUID organizationId,
            @Param("permissionCode") String permissionCode
    );

    @Query("""
                SELECT p.code
                FROM RolePermission rp
                JOIN rp.permission p
                WHERE rp.role.id = :roleId
            """)
    Set<String> findPermissionCodesByRoleId(@Param("roleId") UUID roleId);
}
