package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiKeyStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApiKeyRepository extends JpaRepository<ApiKey, UUID>, JpaSpecificationExecutor<ApiKey> {

    Optional<ApiKey> findByIdAndApiServiceId(UUID id, UUID apiServiceId);

    @EntityGraph(attributePaths = "apiConsumer")
    List<ApiKey> findByKeyPrefixAndStatus(String keyPrefix, ApiKeyStatus status);

    long countByOrganizationId(UUID organizationId);

    void deleteByOrganizationId(UUID organizationId);
}
