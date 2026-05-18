package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.ApiRateLimitPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ApiRateLimitPolicyRepository extends JpaRepository<ApiRateLimitPolicy, UUID> {

    Optional<ApiRateLimitPolicy> findByApiKey_Id(UUID apiKeyId);

    boolean existsByApiKey_Id(UUID apiKeyId);

    Optional<ApiRateLimitPolicy> findByApiKey_IdAndActiveTrue(UUID apiKeyId);

    @Modifying
    @Query("DELETE FROM ApiRateLimitPolicy policy WHERE policy.apiKey.organization.id = :organizationId")
    void deleteByOrganizationId(@Param("organizationId") UUID organizationId);
}
