package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.RouteRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RouteRuleRepository extends JpaRepository<RouteRule, UUID>, JpaSpecificationExecutor<RouteRule> {

    Optional<RouteRule> findByIdAndApiServiceId(UUID id, UUID apiServiceId);

    List<RouteRule> findByApiServiceIdAndActiveTrue(UUID apiServiceId);

    boolean existsByApiServiceIdAndMethodAndPathPatternAndDeletedAtIsNull(
            UUID apiServiceId,
            HttpMethod method,
            String pathPattern
    );

    boolean existsByApiServiceIdAndMethodAndPathPatternAndDeletedAtIsNullAndIdNot(
            UUID apiServiceId,
            HttpMethod method,
            String pathPattern,
            UUID id
    );
}
