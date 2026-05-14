package com.ga.gatekeeper.specification;

import com.ga.gatekeeper.model.ApiKey;
import com.ga.gatekeeper.model.ApiKeyStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ApiKeySpecification {

    private ApiKeySpecification() {
    }

    public static Specification<ApiKey> forApiService(UUID apiServiceId) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("apiService").get("id"), apiServiceId);
    }

    public static Specification<ApiKey> withConsumerId(UUID consumerId) {
        return (root, query, criteriaBuilder) -> {
            if (consumerId == null) {
                return criteriaBuilder.conjunction();
            }
            return criteriaBuilder.equal(root.get("apiConsumer").get("id"), consumerId);
        };
    }

    public static Specification<ApiKey> withSearchCriteria(
            UUID id,
            String name,
            ApiKeyStatus status
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (id != null) {
                predicates.add(criteriaBuilder.equal(root.get("id"), id));
            }

            if (name != null && !name.isBlank()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("name")),
                        "%" + name.toLowerCase() + "%"
                ));
            }

            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<ApiKey> withGeneralSearch(String search) {
        return (root, query, criteriaBuilder) -> {
            if (search == null || search.isBlank()) {
                return criteriaBuilder.conjunction();
            }

            String searchLower = search.toLowerCase().trim();
            List<Predicate> searchPredicates = new ArrayList<>();

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("name")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("keyPrefix")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("scopes")),
                    "%" + searchLower + "%"
            ));

            try {
                UUID idValue = UUID.fromString(search.trim());
                searchPredicates.add(criteriaBuilder.equal(root.get("id"), idValue));
            } catch (IllegalArgumentException ignored) {
                // Not a UUID — skip id match
            }

            try {
                ApiKeyStatus status = ApiKeyStatus.valueOf(search.trim().toUpperCase());
                searchPredicates.add(criteriaBuilder.equal(root.get("status"), status));
            } catch (IllegalArgumentException ignored) {
                // Not a status — skip status match
            }

            return criteriaBuilder.or(searchPredicates.toArray(new Predicate[0]));
        };
    }
}
