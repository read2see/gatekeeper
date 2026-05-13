package com.ga.gatekeeper.specification;

import com.ga.gatekeeper.model.Membership;
import com.ga.gatekeeper.model.MembershipStatus;
import com.ga.gatekeeper.model.OrganizationStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MembershipSpecification {

    private MembershipSpecification() {
    }

    public static Specification<Membership> forActiveUser(UUID userId) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.and(
                criteriaBuilder.equal(root.get("status"), MembershipStatus.ACTIVE),
                criteriaBuilder.equal(root.get("user").get("id"), userId)
        );
    }

    public static Specification<Membership> forOrganization(UUID organizationId) {
        return (root, query, criteriaBuilder) -> criteriaBuilder.and(
                criteriaBuilder.equal(root.get("organization").get("id"), organizationId),
                criteriaBuilder.notEqual(root.get("status"), MembershipStatus.REMOVED)
        );
    }

    public static Specification<Membership> withSearchCriteria(
            UUID membershipId,
            UUID organizationId,
            MembershipStatus membershipStatus,
            OrganizationStatus organizationStatus,
            String roleCode,
            String email,
            String fullName,
            String organizationName,
            String organizationSlug
    ) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (membershipId != null) {
                predicates.add(criteriaBuilder.equal(root.get("id"), membershipId));
            }

            if (organizationId != null) {
                predicates.add(criteriaBuilder.equal(root.get("organization").get("id"), organizationId));
            }

            if (membershipStatus != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), membershipStatus));
            }

            if (organizationStatus != null) {
                predicates.add(criteriaBuilder.equal(root.get("organization").get("status"), organizationStatus));
            }

            if (roleCode != null && !roleCode.isBlank()) {
                predicates.add(criteriaBuilder.equal(root.get("role").get("code"), roleCode));
            }

            if (email != null && !email.isBlank()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("user").get("email")),
                        "%" + email.toLowerCase() + "%"
                ));
            }

            if (fullName != null && !fullName.isBlank()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("user").get("fullName")),
                        "%" + fullName.toLowerCase() + "%"
                ));
            }

            if (organizationName != null && !organizationName.isBlank()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("organization").get("name")),
                        "%" + organizationName.toLowerCase() + "%"
                ));
            }

            if (organizationSlug != null && !organizationSlug.isBlank()) {
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("organization").get("slug")),
                        "%" + organizationSlug.toLowerCase() + "%"
                ));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<Membership> withGeneralSearchForUserOrganizations(String search) {
        return (root, query, criteriaBuilder) -> {
            if (search == null || search.isBlank()) {
                return criteriaBuilder.conjunction();
            }

            String searchLower = search.toLowerCase().trim();
            List<Predicate> searchPredicates = new ArrayList<>();

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("organization").get("name")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("organization").get("slug")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("role").get("code")),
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

    public static Specification<Membership> withGeneralSearchForOrganizationMembers(String search) {
        return (root, query, criteriaBuilder) -> {
            if (search == null || search.isBlank()) {
                return criteriaBuilder.conjunction();
            }

            String searchLower = search.toLowerCase().trim();
            List<Predicate> searchPredicates = new ArrayList<>();

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("user").get("email")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("user").get("fullName")),
                    "%" + searchLower + "%"
            ));

            searchPredicates.add(criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("role").get("code")),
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
