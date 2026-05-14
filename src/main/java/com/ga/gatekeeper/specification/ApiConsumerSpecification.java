package com.ga.gatekeeper.specification;

import com.ga.gatekeeper.model.ApiConsumer;
import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiConsumerType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ApiConsumerSpecification {

    private ApiConsumerSpecification() {
    }

    public static Specification<ApiConsumer> forOrganization(UUID organizationId) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(root.get("organization").get("id"), organizationId);
    }

    public static Specification<ApiConsumer> excludingArchived() {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.notEqual(root.get("status"), ApiConsumerStatus.ARCHIVED);
    }

    public static Specification<ApiConsumer> withSearchCriteria(
            UUID id,
            String name,
            ApiConsumerType type,
            ApiConsumerStatus status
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

            if (type != null) {
                predicates.add(criteriaBuilder.equal(root.get("type"), type));
            }

            if (status != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), status));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<ApiConsumer> withGeneralSearch(String search) {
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

            try {
                UUID idValue = UUID.fromString(search.trim());
                searchPredicates.add(criteriaBuilder.equal(root.get("id"), idValue));
            } catch (IllegalArgumentException ignored) {
                // Not a UUID — skip id match
            }

            try {
                ApiConsumerType type = ApiConsumerType.valueOf(search.trim().toUpperCase());
                searchPredicates.add(criteriaBuilder.equal(root.get("type"), type));
            } catch (IllegalArgumentException ignored) {
                // Not a type — skip type match
            }

            try {
                ApiConsumerStatus status = ApiConsumerStatus.valueOf(search.trim().toUpperCase());
                searchPredicates.add(criteriaBuilder.equal(root.get("status"), status));
            } catch (IllegalArgumentException ignored) {
                // Not a status — skip status match
            }

            return criteriaBuilder.or(searchPredicates.toArray(new Predicate[0]));
        };
    }
}
