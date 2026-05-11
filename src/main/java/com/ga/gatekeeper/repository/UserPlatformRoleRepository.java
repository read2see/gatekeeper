package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.UserPlatformRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UserPlatformRoleRepository extends JpaRepository<UserPlatformRole, UUID> {

    @Query("""
                SELECT assignment FROM UserPlatformRole assignment
                JOIN FETCH assignment.role 
                WHERE assignment.user.id = :userId
            """)
    List<UserPlatformRole> findByUserId(@Param("userId") UUID userId);
}
