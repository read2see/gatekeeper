package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.PageMetaFactory;
import com.ga.gatekeeper.dto.mapper.RouteRuleMapper;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.route.RouteRuleResponse;
import com.ga.gatekeeper.exception.ApiServiceNotFoundException;
import com.ga.gatekeeper.exception.DuplicateRouteRuleException;
import com.ga.gatekeeper.exception.InvalidRouteRuleException;
import com.ga.gatekeeper.exception.RouteRuleNotFoundException;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.model.RouteRule;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.repository.RouteRuleRepository;
import com.ga.gatekeeper.specification.RouteRuleSpecification;
import com.ga.gatekeeper.util.PageableSortMapper;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.util.AntPathMatcher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class RouteRuleService {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();
    private static final Map<String, String> SORT_PROPERTY_ALIASES = PageableSortMapper.withTimestampAliases(Map.ofEntries(
            Map.entry("path", "pathPattern"),
            Map.entry("path_pattern", "pathPattern"),
            Map.entry("required_scope", "requiredScope")
    ));

    private final OrgAuthorizationService orgAuthorizationService;
    private final ApiServiceRepository apiServiceRepository;
    private final RouteRuleRepository routeRuleRepository;
    private final RouteRuleMapper routeRuleMapper;

    public RouteRuleService(
            OrgAuthorizationService orgAuthorizationService,
            ApiServiceRepository apiServiceRepository,
            RouteRuleRepository routeRuleRepository,
            RouteRuleMapper routeRuleMapper
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.apiServiceRepository = apiServiceRepository;
        this.routeRuleRepository = routeRuleRepository;
        this.routeRuleMapper = routeRuleMapper;
    }

    @Transactional
    public RouteRule create(
            UUID organizationId,
            UUID serviceId,
            HttpMethod method,
            String pathPattern,
            String requiredScope
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_ROUTE_RULES_CREATE);

        ApiService apiService = requireMutableService(organizationId, serviceId);
        String normalizedPathPattern = validateAndNormalizePathPattern(pathPattern);
        String normalizedRequiredScope = validateRequiredScope(requiredScope);

        if (routeRuleRepository.existsByApiServiceIdAndMethodAndPathPatternAndDeletedAtIsNull(
                serviceId, method, normalizedPathPattern)) {
            throw new DuplicateRouteRuleException(method.name(), normalizedPathPattern);
        }

        RouteRule routeRule = new RouteRule();
        routeRule.setApiService(apiService);
        routeRule.setMethod(method);
        routeRule.setPathPattern(normalizedPathPattern);
        routeRule.setRequiredScope(normalizedRequiredScope);
        routeRule.setActive(true);

        return routeRuleRepository.save(routeRule);
    }

    @Transactional
    public RouteRuleUpsertResult upsert(
            UUID organizationId,
            UUID serviceId,
            HttpMethod method,
            String pathPattern,
            String requiredScope
    ) {
        String normalizedPathPattern = validateAndNormalizePathPattern(pathPattern);
        String normalizedRequiredScope = validateRequiredScope(requiredScope);

        Optional<RouteRule> existing = routeRuleRepository
                .findByApiServiceIdAndMethodAndPathPatternAndDeletedAtIsNull(
                        serviceId, method, normalizedPathPattern);

        if (existing.isPresent()) {
            RouteRule routeRule = update(
                    organizationId,
                    serviceId,
                    existing.get().getId(),
                    null,
                    null,
                    normalizedRequiredScope,
                    null
            );
            return new RouteRuleUpsertResult(routeRule, RouteRuleUpsertResult.Outcome.UPDATED);
        }

        RouteRule routeRule = create(
                organizationId,
                serviceId,
                method,
                normalizedPathPattern,
                normalizedRequiredScope
        );
        return new RouteRuleUpsertResult(routeRule, RouteRuleUpsertResult.Outcome.CREATED);
    }

    public ListResponse<RouteRuleResponse> list(
            UUID organizationId,
            UUID serviceId,
            Pageable pageable,
            UUID id,
            HttpMethod method,
            String pathPattern,
            String requiredScope,
            Boolean active,
            String search
    ) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_ROUTE_RULES_VIEW);
        requireVisibleService(organizationId, serviceId);

        Specification<RouteRule> spec = RouteRuleSpecification.forApiService(serviceId)
                .and(RouteRuleSpecification.excludeSoftDeleted())
                .and(RouteRuleSpecification.withSearchCriteria(id, method, pathPattern, requiredScope, active))
                .and(RouteRuleSpecification.withGeneralSearch(search));

        Page<RouteRule> page = routeRuleRepository.findAll(spec, PageableSortMapper.map(pageable, SORT_PROPERTY_ALIASES));
        List<RouteRuleResponse> items = routeRuleMapper.toRouteRuleResponses(page.getContent());

        return new ListResponse<>(items, PageMetaFactory.from(page));
    }

    public RouteRule get(UUID organizationId, UUID serviceId, UUID routeRuleId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_ROUTE_RULES_VIEW);
        requireVisibleService(organizationId, serviceId);
        return requireVisibleRouteRule(serviceId, routeRuleId);
    }

    @Transactional
    public RouteRule update(
            UUID organizationId,
            UUID serviceId,
            UUID routeRuleId,
            HttpMethod method,
            String pathPattern,
            String requiredScope,
            Boolean active
    ) {
        String permission = Boolean.FALSE.equals(active)
                ? PermissionCodes.ORG_ROUTE_RULES_DEACTIVATE
                : PermissionCodes.ORG_ROUTE_RULES_UPDATE;
        orgAuthorizationService.requireOrgPermission(organizationId, permission);
        requireMutableService(organizationId, serviceId);

        RouteRule routeRule = requireVisibleRouteRule(serviceId, routeRuleId);

        HttpMethod targetMethod = method != null ? method : routeRule.getMethod();
        String targetPathPattern = pathPattern != null
                ? validateAndNormalizePathPattern(pathPattern)
                : routeRule.getPathPattern();

        if (method != null || pathPattern != null) {
            ensureUniqueRouteRule(serviceId, routeRuleId, targetMethod, targetPathPattern);
            routeRule.setMethod(targetMethod);
            routeRule.setPathPattern(targetPathPattern);
        }

        if (requiredScope != null) {
            routeRule.setRequiredScope(validateRequiredScope(requiredScope));
        }

        if (active != null) {
            routeRule.setActive(active);
        }

        return routeRuleRepository.save(routeRule);
    }

    @Transactional
    public RouteRule updateStatus(UUID organizationId, UUID serviceId, UUID routeRuleId, boolean active) {
        String permission = active
                ? PermissionCodes.ORG_ROUTE_RULES_UPDATE
                : PermissionCodes.ORG_ROUTE_RULES_DEACTIVATE;
        orgAuthorizationService.requireOrgPermission(organizationId, permission);
        requireMutableService(organizationId, serviceId);

        RouteRule routeRule = requireVisibleRouteRule(serviceId, routeRuleId);
        routeRule.setActive(active);

        return routeRuleRepository.save(routeRule);
    }

    @Transactional
    public RouteRule delete(UUID organizationId, UUID serviceId, UUID routeRuleId) {
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_ROUTE_RULES_DEACTIVATE);
        requireMutableService(organizationId, serviceId);

        RouteRule routeRule = requireVisibleRouteRule(serviceId, routeRuleId);
        routeRule.setActive(false);
        routeRule.setDeletedAt(LocalDateTime.now());

        return routeRuleRepository.save(routeRule);
    }

    private ApiService requireVisibleService(UUID organizationId, UUID serviceId) {
        ApiService apiService = apiServiceRepository.findByIdAndOrganizationId(serviceId, organizationId)
                .orElseThrow(ApiServiceNotFoundException::new);

        if (apiService.getStatus() == ApiServiceStatus.ARCHIVED) {
            throw new ApiServiceNotFoundException();
        }

        return apiService;
    }

    private ApiService requireMutableService(UUID organizationId, UUID serviceId) {
        return requireVisibleService(organizationId, serviceId);
    }

    private RouteRule requireVisibleRouteRule(UUID serviceId, UUID routeRuleId) {
        RouteRule routeRule = routeRuleRepository.findByIdAndApiServiceId(routeRuleId, serviceId)
                .orElseThrow(RouteRuleNotFoundException::new);

        if (routeRule.getDeletedAt() != null) {
            throw new RouteRuleNotFoundException();
        }

        return routeRule;
    }

    private void ensureUniqueRouteRule(
            UUID serviceId,
            UUID routeRuleId,
            HttpMethod method,
            String pathPattern
    ) {
        if (routeRuleRepository.existsByApiServiceIdAndMethodAndPathPatternAndDeletedAtIsNullAndIdNot(
                serviceId, method, pathPattern, routeRuleId)) {
            throw new DuplicateRouteRuleException(method.name(), pathPattern);
        }
    }

    private static String validateAndNormalizePathPattern(String pathPattern) {
        if (pathPattern == null || pathPattern.isBlank()) {
            throw new InvalidRouteRuleException("Path pattern is required");
        }

        String normalized = pathPattern.trim();
        if (!normalized.startsWith("/")) {
            throw new InvalidRouteRuleException("Path pattern must start with '/'");
        }

        validatePathPatternSyntax(normalized);

        return normalized;
    }

    private static void validatePathPatternSyntax(String pathPattern) {
        String samplePath = pathPattern
                .replace("**", "sample")
                .replace("*", "sample")
                .replaceAll("\\{[^}]+\\}", "sample");

        try {
            if (!PATH_MATCHER.match(pathPattern, samplePath)) {
                throw new InvalidRouteRuleException("Invalid path pattern");
            }
        } catch (IllegalArgumentException ex) {
            throw new InvalidRouteRuleException("Invalid path pattern: " + ex.getMessage());
        }
    }

    private static String validateRequiredScope(String requiredScope) {
        if (requiredScope == null || requiredScope.isBlank()) {
            throw new InvalidRouteRuleException("Required scope is required");
        }

        String normalized = requiredScope.trim();
        if (normalized.length() > 255) {
            throw new InvalidRouteRuleException("Required scope must be at most 255 characters");
        }

        return normalized;
    }

    public record RouteRuleUpsertResult(RouteRule routeRule, Outcome outcome) {

        public enum Outcome {
            CREATED,
            UPDATED
        }
    }
}
