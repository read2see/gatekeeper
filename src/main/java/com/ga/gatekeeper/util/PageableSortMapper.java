package com.ga.gatekeeper.util;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.HashMap;
import java.util.Map;

public final class PageableSortMapper {

    public static final Map<String, String> TIMESTAMP_ALIASES = Map.ofEntries(
            Map.entry("created", "createdAt"),
            Map.entry("created_at", "createdAt"),
            Map.entry("updated", "updatedAt"),
            Map.entry("updated_at", "updatedAt"),
            Map.entry("deleted", "deletedAt"),
            Map.entry("deleted_at", "deletedAt")
    );

    private PageableSortMapper() {
    }

    public static Pageable map(Pageable pageable, Map<String, String> propertyAliases) {
        if (pageable.isUnpaged() || pageable.getSort().isUnsorted()) {
            return pageable;
        }

        Sort mappedSort = Sort.by(pageable.getSort().stream()
                .map(order -> order.withProperty(propertyAliases.getOrDefault(order.getProperty(), order.getProperty())))
                .toList());

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), mappedSort);
    }

    public static Map<String, String> withTimestampAliases(Map<String, String> propertyAliases) {
        Map<String, String> aliases = new HashMap<>(TIMESTAMP_ALIASES);
        aliases.putAll(propertyAliases);
        return Map.copyOf(aliases);
    }
}
