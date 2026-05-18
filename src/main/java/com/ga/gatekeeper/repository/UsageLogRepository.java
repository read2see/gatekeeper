package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.UsageLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface UsageLogRepository extends JpaRepository<UsageLog, UUID>, JpaSpecificationExecutor<UsageLog> {

    Optional<UsageLog> findByIdAndOrganizationId(UUID id, UUID organizationId);

    void deleteByOrganizationId(UUID organizationId);
}
