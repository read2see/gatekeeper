package com.ga.gatekeeper.specification;

import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.ApiServiceStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ApiServiceSpecification {

    private ApiServiceSpecification() {
    }

    public static Specification<ApiService> forOrganization(UUID organizationId) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("organization").get("id"), organizationId);
    }

    public static Specification<ApiService> excludingArchived() {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.notEqual(root.get("status"), ApiServiceStatus.ARCHIVED);
    }

    public static Specification<ApiService> withSearchCriteria(
            UUID id,
            String name,
            String slug,
            ApiServiceStatus status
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

            if (slug != null && !slug.isBlank()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("slug")),
                        "%" + slug.toLowerCase() + "%"
                ));
            }

            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<ApiService> withGeneralSearch(String search) {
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
                    criteriaBuilder.lower(root.get("slug")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("baseUrl")),
                    "%" + searchLower + "%"
            ));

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
