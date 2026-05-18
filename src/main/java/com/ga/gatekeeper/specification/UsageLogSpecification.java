package com.ga.gatekeeper.specification;

import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.UsageLog;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class UsageLogSpecification {

    private UsageLogSpecification() {
    }

    public static Specification<UsageLog> forOrganization(UUID organizationId) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("organization").get("id"), organizationId);
    }

    public static Specification<UsageLog> withOptionalOrganization(UUID organizationId) {
        return (root, query, criteriaBuilder) -> {
            if (organizationId == null) {
                return criteriaBuilder.conjunction();
            }
            return criteriaBuilder.equal(root.get("organization").get("id"), organizationId);
        };
    }

    public static Specification<UsageLog> withSearchCriteria(
            UUID apiServiceId,
            UUID apiConsumerId,
            UUID apiKeyId,
            Integer statusCode,
            Boolean rateLimited,
            HttpMethod method,
            String errorCode,
            LocalDateTime createdFrom,
            LocalDateTime createdTo
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (apiServiceId != null) {
                predicates.add(criteriaBuilder.equal(root.get("apiService").get("id"), apiServiceId));
            }

            if (apiConsumerId != null) {
                predicates.add(criteriaBuilder.equal(root.get("apiConsumer").get("id"), apiConsumerId));
            }

            if (apiKeyId != null) {
                predicates.add(criteriaBuilder.equal(root.get("apiKey").get("id"), apiKeyId));
            }

            if (statusCode != null) {
                predicates.add(criteriaBuilder.equal(root.get("statusCode"), statusCode));
            }

            if (rateLimited != null) {
                predicates.add(criteriaBuilder.equal(root.get("rateLimited"), rateLimited));
            }

            if (method != null) {
                predicates.add(criteriaBuilder.equal(root.get("method"), method));
            }

            if (errorCode != null && !errorCode.isBlank()) {
                predicates.add(criteriaBuilder.equal(root.get("errorCode"), errorCode));
            }

            if (createdFrom != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("createdAt"), createdFrom));
            }

            if (createdTo != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("createdAt"), createdTo));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<UsageLog> withGeneralSearch(String search) {
        return (root, query, criteriaBuilder) -> {
            if (search == null || search.isBlank()) {
                return criteriaBuilder.conjunction();
            }

            String searchLower = search.toLowerCase().trim();
            List<Predicate> searchPredicates = new ArrayList<>();

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("path")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("requestId")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("targetUrl")),
                    "%" + searchLower + "%"
            ));

            return criteriaBuilder.or(searchPredicates.toArray(new Predicate[0]));
        };
    }
}
