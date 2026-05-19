package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.ApiConsumer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface ApiConsumerRepository extends JpaRepository<ApiConsumer, UUID>, JpaSpecificationExecutor<ApiConsumer> {

    Optional<ApiConsumer> findByIdAndOrganizationId(UUID id, UUID organizationId);

    long countByOrganizationId(UUID organizationId);

    void deleteByOrganizationId(UUID organizationId);
}
