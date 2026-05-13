package com.ga.gatekeeper.util;

import java.util.function.Predicate;

public final class SlugUtils {

    private SlugUtils() {
    }

    public static String toSlug(String value) {
        if (value == null) {
            return "";
        }
        return value.trim()
                .toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }

    public static String resolveUniqueSlug(String baseSlug, Predicate<String> slugTaken) {
        if (!slugTaken.test(baseSlug)) {
            return baseSlug;
        }

        int suffix = 2;
        String candidate;
        do {
            candidate = baseSlug + "-" + suffix;
            suffix++;
        } while (slugTaken.test(candidate));

        return candidate;
    }
}
