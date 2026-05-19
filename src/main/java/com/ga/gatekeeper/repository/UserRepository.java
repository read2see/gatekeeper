package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.User;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE User user
            SET user.fullName = :fullName,
                user.updatedAt = :updatedAt
            WHERE user.id = :userId
            """)
    int updateFullNameById(
            @Param("userId") UUID userId,
            @Param("fullName") String fullName,
            @Param("updatedAt") LocalDateTime updatedAt
    );
}
