package com.ga.gatekeeper.specification;

import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.RouteRule;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class RouteRuleSpecification {

    private RouteRuleSpecification() {
    }

    public static Specification<RouteRule> forApiService(UUID apiServiceId) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("apiService").get("id"), apiServiceId);
    }

    public static Specification<RouteRule> excludeSoftDeleted() {
        return (root, query, criteriaBuilder) -> criteriaBuilder.isNull(root.get("deletedAt"));
    }

    public static Specification<RouteRule> withSearchCriteria(
            UUID id,
            HttpMethod method,
            String pathPattern,
            String requiredScope,
            Boolean active
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (id != null) {
                predicates.add(criteriaBuilder.equal(root.get("id"), id));
            }

            if (method != null) {
                predicates.add(criteriaBuilder.equal(root.get("method"), method));
            }

            if (pathPattern != null && !pathPattern.isBlank()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("pathPattern")),
                        "%" + pathPattern.toLowerCase() + "%"
                ));
            }

            if (requiredScope != null && !requiredScope.isBlank()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("requiredScope")),
                        "%" + requiredScope.toLowerCase() + "%"
                ));
            }

            if (active != null) {
                predicates.add(criteriaBuilder.equal(root.get("active"), active));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<RouteRule> withGeneralSearch(String search) {
        return (root, query, criteriaBuilder) -> {
            if (search == null || search.isBlank()) {
                return criteriaBuilder.conjunction();
            }

            String searchLower = search.toLowerCase().trim();
            List<Predicate> searchPredicates = new ArrayList<>();

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("pathPattern")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("requiredScope")),
                    "%" + searchLower + "%"
            ));

            try {
                HttpMethod method = HttpMethod.valueOf(search.trim().toUpperCase());
                searchPredicates.add(criteriaBuilder.equal(root.get("method"), method));
            } catch (IllegalArgumentException ignored) {
                // Not an HTTP method — skip method match
            }

            try {
                UUID idValue = UUID.fromString(search.trim());
                searchPredicates.add(criteriaBuilder.equal(root.get("id"), idValue));
            } catch (IllegalArgumentException ignored) {
                // Not a UUID — skip id match
            }

            return criteriaBuilder.or(searchPredicates.toArray(new Predicate[0]));
        };
    }
}
