package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.ApiService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface ApiServiceRepository extends JpaRepository<ApiService, UUID>, JpaSpecificationExecutor<ApiService> {

    Optional<ApiService> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<ApiService> findByOrganizationIdAndSlug(UUID organizationId, String slug);

    boolean existsByOrganizationIdAndSlug(UUID organizationId, String slug);

    boolean existsByOrganizationIdAndSlugAndIdNot(UUID organizationId, String slug, UUID id);

    long countByOrganizationId(UUID organizationId);

    void deleteByOrganizationId(UUID organizationId);
}
