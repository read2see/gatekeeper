package com.ga.gatekeeper.imports.postman;

import org.springframework.util.AntPathMatcher;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

public final class PostmanPathNormalizer {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();
    private static final Pattern POSTMAN_PATH_PARAM = Pattern.compile("^:([A-Za-z0-9_]+)$");
    private static final Pattern POSTMAN_VARIABLE = Pattern.compile("^\\{\\{([A-Za-z0-9_]+)\\}\\}$");

    private PostmanPathNormalizer() {
    }

    public static Optional<String> normalize(PostmanUrl url) {
        if (url == null) {
            return Optional.empty();
        }

        if (url.getPath() != null && !url.getPath().isEmpty()) {
            return normalizePathSegments(url.getPath());
        }

        if (url.getRaw() != null && !url.getRaw().isBlank()) {
            return normalizeRawUrl(url.getRaw());
        }

        return Optional.empty();
    }

    public static Optional<String> normalizeRawUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return Optional.empty();
        }

        String withoutQuery = rawUrl.trim().split("\\?", 2)[0].trim();
        if (withoutQuery.isBlank()) {
            return Optional.empty();
        }

        String path = extractPathFromRaw(withoutQuery);
        if (path == null || path.isBlank()) {
            return Optional.empty();
        }

        return validateAndNormalizePath(path);
    }

    public static Optional<String> normalizePathSegments(List<String> segments) {
        if (segments == null || segments.isEmpty()) {
            return Optional.empty();
        }

        List<String> normalizedSegments = new ArrayList<>();
        for (String segment : segments) {
            if (segment == null || segment.isBlank()) {
                continue;
            }
            normalizedSegments.add(normalizeSegment(segment.trim()));
        }

        if (normalizedSegments.isEmpty()) {
            return Optional.empty();
        }

        String path = "/" + String.join("/", normalizedSegments);
        return validateAndNormalizePath(path);
    }

    private static String extractPathFromRaw(String raw) {
        if (raw.startsWith("{{")) {
            int endVariable = raw.indexOf("}}");
            if (endVariable >= 0) {
                String remainder = raw.substring(endVariable + 2);
                if (remainder.startsWith("/")) {
                    return normalizePathString(remainder);
                }
                if (remainder.isBlank()) {
                    return null;
                }
            }
        }

        if (raw.contains("://")) {
            try {
                URI uri = URI.create(raw);
                String path = uri.getPath();
                if (path == null || path.isBlank()) {
                    return null;
                }
                return normalizePathString(path);
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }

        return normalizePathString(raw);
    }

    private static String normalizePathString(String path) {
        String trimmed = path.trim();
        if (trimmed.isBlank()) {
            return null;
        }

        if (!trimmed.startsWith("/")) {
            trimmed = "/" + trimmed;
        }

        String[] segments = trimmed.split("/");
        List<String> normalizedSegments = new ArrayList<>();
        for (int i = 0; i < segments.length; i++) {
            String segment = segments[i];
            if (segment.isBlank()) {
                continue;
            }
            normalizedSegments.add(normalizeSegment(segment));
        }

        if (normalizedSegments.isEmpty()) {
            return "/";
        }

        return "/" + String.join("/", normalizedSegments);
    }

    private static String normalizeSegment(String segment) {
        var pathParamMatcher = POSTMAN_PATH_PARAM.matcher(segment);
        if (pathParamMatcher.matches()) {
            return "{" + pathParamMatcher.group(1) + "}";
        }

        var variableMatcher = POSTMAN_VARIABLE.matcher(segment);
        if (variableMatcher.matches()) {
            return "{" + variableMatcher.group(1) + "}";
        }

        return segment;
    }

    private static Optional<String> validateAndNormalizePath(String pathPattern) {
        if (pathPattern == null || pathPattern.isBlank()) {
            return Optional.empty();
        }

        String normalized = pathPattern.trim();
        if (!normalized.startsWith("/")) {
            return Optional.empty();
        }

        if (!isValidPathPatternSyntax(normalized)) {
            return Optional.empty();
        }

        return Optional.of(normalized);
    }

    private static boolean isValidPathPatternSyntax(String pathPattern) {
        String samplePath = pathPattern
                .replace("**", "sample")
                .replace("*", "sample")
                .replaceAll("\\{[^}]+\\}", "sample");

        try {
            return PATH_MATCHER.match(pathPattern, samplePath);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
