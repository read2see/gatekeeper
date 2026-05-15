package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.ApiRateLimitPolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ApiRateLimitPolicyRepository extends JpaRepository<ApiRateLimitPolicy, UUID> {

    Optional<ApiRateLimitPolicy> findByApiKey_Id(UUID apiKeyId);

    boolean existsByApiKey_Id(UUID apiKeyId);

    Optional<ApiRateLimitPolicy> findByApiKey_IdAndActiveTrue(UUID apiKeyId);
}
