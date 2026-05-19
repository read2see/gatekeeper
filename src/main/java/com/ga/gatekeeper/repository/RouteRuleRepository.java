package com.ga.gatekeeper.repository;

import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.RouteRule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RouteRuleRepository extends JpaRepository<RouteRule, UUID>, JpaSpecificationExecutor<RouteRule> {

    Optional<RouteRule> findByIdAndApiServiceId(UUID id, UUID apiServiceId);

    List<RouteRule> findByApiServiceIdAndActiveTrue(UUID apiServiceId);

    Optional<RouteRule> findByApiServiceIdAndMethodAndPathPatternAndDeletedAtIsNull(
            UUID apiServiceId,
            HttpMethod method,
            String pathPattern
    );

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

    @Modifying
    @Query("DELETE FROM RouteRule routeRule WHERE routeRule.apiService.organization.id = :organizationId")
    void deleteByOrganizationId(@Param("organizationId") UUID organizationId);
}
