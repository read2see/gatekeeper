package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.UserPlatformRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserPlatformRoleRepository extends JpaRepository<UserPlatformRole, UUID> {

    @Query("""
                SELECT assignment FROM UserPlatformRole assignment
                JOIN FETCH assignment.role 
                WHERE assignment.user.id = :userId
            """)
    List<UserPlatformRole> findByUserId(@Param("userId") UUID userId);

    @Query("""
                SELECT assignment FROM UserPlatformRole assignment
                JOIN FETCH assignment.role
                WHERE assignment.user.id = :userId
                AND assignment.role.id = :roleId
            """)
    Optional<UserPlatformRole> findByUserIdAndRoleId(
            @Param("userId") UUID userId,
            @Param("roleId") UUID roleId
    );

    boolean existsByUserIdAndRoleId(UUID userId, UUID roleId);

    @Query("""
                SELECT COUNT(upr) FROM UserPlatformRole upr
                JOIN upr.user u
                WHERE upr.role.code = :roleCode
                AND u.active = true
                AND u.deletedAt IS NULL
            """)
    long countByRoleCode(@Param("roleCode") String roleCode);
}
