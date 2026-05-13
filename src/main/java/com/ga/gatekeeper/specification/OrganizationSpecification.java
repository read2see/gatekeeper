package com.ga.gatekeeper.specification;

import com.ga.gatekeeper.model.Organization;
import com.ga.gatekeeper.model.OrganizationStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class OrganizationSpecification {

    private OrganizationSpecification() {
    }

    public static Specification<Organization> withSearchCriteria(
            UUID id,
            String name,
            String slug,
            OrganizationStatus status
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

    public static Specification<Organization> withGeneralSearch(String search) {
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
