package com.ga.gatekeeper.service;

import com.ga.gatekeeper.dto.mapper.ApiServiceMapper;
import com.ga.gatekeeper.dto.response.service.PostmanImportIssue;
import com.ga.gatekeeper.dto.response.service.PostmanImportResponse;
import com.ga.gatekeeper.exception.ApiServiceNotFoundException;
import com.ga.gatekeeper.exception.InvalidPostmanCollectionException;
import com.ga.gatekeeper.imports.postman.ParsedPostmanRequest;
import com.ga.gatekeeper.imports.postman.PostmanCollection;
import com.ga.gatekeeper.imports.postman.PostmanCollectionParser;
import com.ga.gatekeeper.imports.postman.PostmanPathNormalizer;
import com.ga.gatekeeper.imports.postman.PostmanUrl;
import com.ga.gatekeeper.imports.postman.PostmanVariable;
import com.ga.gatekeeper.model.ApiService;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.PermissionCodes;
import com.ga.gatekeeper.repository.ApiServiceRepository;
import com.ga.gatekeeper.service.RouteRuleService.RouteRuleUpsertResult;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class PostmanImportService {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> BASE_URL_VARIABLE_KEYS = Set.of("baseurl", "base_url", "host", "url");

    private final OrgAuthorizationService orgAuthorizationService;
    private final ApiServiceService apiServiceService;
    private final RouteRuleService routeRuleService;
    private final ApiServiceRepository apiServiceRepository;
    private final ApiServiceMapper apiServiceMapper;
    private final PostmanCollectionParser postmanCollectionParser;

    public PostmanImportService(
            OrgAuthorizationService orgAuthorizationService,
            ApiServiceService apiServiceService,
            RouteRuleService routeRuleService,
            ApiServiceRepository apiServiceRepository,
            ApiServiceMapper apiServiceMapper,
            PostmanCollectionParser postmanCollectionParser
    ) {
        this.orgAuthorizationService = orgAuthorizationService;
        this.apiServiceService = apiServiceService;
        this.routeRuleService = routeRuleService;
        this.apiServiceRepository = apiServiceRepository;
        this.apiServiceMapper = apiServiceMapper;
        this.postmanCollectionParser = postmanCollectionParser;
    }

    @Transactional
    public PostmanImportResponse importCollection(
            UUID organizationId,
            MultipartFile file,
            String defaultRequiredScope,
            UUID serviceId,
            String nameOverride,
            String slugOverride,
            String baseUrlOverride
    ) {
        validateFile(file);

        byte[] json = readFileBytes(file);
        PostmanCollection collection = postmanCollectionParser.parse(json);
        List<ParsedPostmanRequest> requests = postmanCollectionParser.flattenRequests(collection);

        ApiService apiService = resolveTargetService(
                organizationId,
                serviceId,
                collection,
                requests,
                nameOverride,
                slugOverride,
                baseUrlOverride
        );

        int routesCreated = 0;
        int routesUpdated = 0;
        int routesSkipped = 0;
        List<PostmanImportIssue> issues = new ArrayList<>();

        for (ParsedPostmanRequest request : requests) {
            Optional<HttpMethod> method = parseHttpMethod(request.method());
            if (method.isEmpty()) {
                routesSkipped++;
                issues.add(new PostmanImportIssue(
                        request.name(),
                        "Unsupported HTTP method: " + request.method()
                ));
                continue;
            }

            Optional<String> pathPattern = PostmanPathNormalizer.normalize(request.url());
            if (pathPattern.isEmpty()) {
                routesSkipped++;
                issues.add(new PostmanImportIssue(
                        request.name(),
                        "Could not normalize URL path"
                ));
                continue;
            }

            RouteRuleUpsertResult result = routeRuleService.upsert(
                    organizationId,
                    apiService.getId(),
                    method.get(),
                    pathPattern.get(),
                    defaultRequiredScope
            );

            if (result.outcome() == RouteRuleUpsertResult.Outcome.CREATED) {
                routesCreated++;
            } else {
                routesUpdated++;
            }
        }

        return new PostmanImportResponse(
                apiServiceMapper.toApiServiceResponse(apiService),
                routesCreated,
                routesUpdated,
                routesSkipped,
                issues
        );
    }

    private ApiService resolveTargetService(
            UUID organizationId,
            UUID serviceId,
            PostmanCollection collection,
            List<ParsedPostmanRequest> requests,
            String nameOverride,
            String slugOverride,
            String baseUrlOverride
    ) {
        if (serviceId == null) {
            orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_SERVICES_CREATE);
            orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_ROUTE_RULES_CREATE);

            String name = resolveServiceName(collection, nameOverride);
            String baseUrl = resolveBaseUrl(collection, requests, baseUrlOverride);

            return apiServiceService.create(
                    organizationId,
                    name,
                    slugOverride,
                    baseUrl,
                    null,
                    null
            );
        }

        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_ROUTE_RULES_CREATE);
        orgAuthorizationService.requireOrgPermission(organizationId, PermissionCodes.ORG_ROUTE_RULES_UPDATE);

        return loadExistingService(organizationId, serviceId);
    }

    private ApiService loadExistingService(UUID organizationId, UUID serviceId) {
        ApiService apiService = apiServiceRepository.findByIdAndOrganizationId(serviceId, organizationId)
                .orElseThrow(ApiServiceNotFoundException::new);

        if (apiService.getStatus() == ApiServiceStatus.ARCHIVED) {
            throw new ApiServiceNotFoundException();
        }

        return apiService;
    }

    private static String resolveServiceName(PostmanCollection collection, String nameOverride) {
        if (nameOverride != null && !nameOverride.isBlank()) {
            return nameOverride.trim();
        }

        if (collection.getInfo() != null
                && collection.getInfo().getName() != null
                && !collection.getInfo().getName().isBlank()) {
            return collection.getInfo().getName().trim();
        }

        throw new InvalidPostmanCollectionException(
                "Service name is required; provide 'name' or include info.name in the collection"
        );
    }

    private static String resolveBaseUrl(
            PostmanCollection collection,
            List<ParsedPostmanRequest> requests,
            String baseUrlOverride
    ) {
        if (baseUrlOverride != null && !baseUrlOverride.isBlank()) {
            return baseUrlOverride.trim();
        }

        String fromVariable = extractBaseUrlFromVariables(collection);
        if (fromVariable != null) {
            return fromVariable;
        }

        for (ParsedPostmanRequest request : requests) {
            String fromRequest = extractBaseUrlFromUrl(request.url());
            if (fromRequest != null) {
                return fromRequest;
            }
        }

        throw new InvalidPostmanCollectionException(
                "Base URL is required; provide 'baseUrl', a collection variable (baseUrl, base_url, host, url), "
                        + "or a request with a concrete host"
        );
    }

    private static String extractBaseUrlFromVariables(PostmanCollection collection) {
        if (collection.getVariable() == null) {
            return null;
        }

        for (PostmanVariable variable : collection.getVariable()) {
            if (variable.getKey() == null) {
                continue;
            }

            String normalizedKey = variable.getKey().trim().toLowerCase(Locale.ROOT);
            if (!BASE_URL_VARIABLE_KEYS.contains(normalizedKey)) {
                continue;
            }

            String candidate = normalizeBaseUrlCandidate(variable.getValue());
            if (candidate != null) {
                return candidate;
            }
        }

        return null;
    }

    private static String extractBaseUrlFromUrl(PostmanUrl url) {
        if (url == null) {
            return null;
        }

        if (url.getRaw() != null && !url.getRaw().isBlank()) {
            String withoutQuery = url.getRaw().trim().split("\\?", 2)[0].trim();
            if (withoutQuery.contains("://")) {
                try {
                    URI uri = URI.create(withoutQuery);
                    String baseUrl = buildBaseUrl(uri);
                    if (baseUrl != null) {
                        return baseUrl;
                    }
                } catch (IllegalArgumentException ignored) {
                    // fall through
                }
            }
        }

        if (url.getHost() == null || url.getHost().isEmpty()) {
            return null;
        }

        List<String> concreteHostParts = url.getHost().stream()
                .filter(part -> part != null && !part.isBlank() && !isPostmanVariable(part))
                .toList();

        if (concreteHostParts.isEmpty()) {
            return null;
        }

        return normalizeBaseUrlCandidate("https://" + String.join(".", concreteHostParts));
    }

    private static String buildBaseUrl(URI uri) {
        if (uri.getScheme() == null || uri.getHost() == null) {
            return null;
        }

        StringBuilder baseUrl = new StringBuilder();
        baseUrl.append(uri.getScheme()).append("://").append(uri.getHost());
        if (uri.getPort() > 0) {
            baseUrl.append(":").append(uri.getPort());
        }
        return baseUrl.toString();
    }

    private static String normalizeBaseUrlCandidate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String trimmed = value.trim();
        if (isPostmanVariable(trimmed)) {
            return null;
        }

        try {
            URI uri = URI.create(trimmed);
            if (uri.getScheme() == null || uri.getHost() == null) {
                return null;
            }
            return buildBaseUrl(uri);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static boolean isPostmanVariable(String value) {
        return value.startsWith("{{") && value.endsWith("}}");
    }

    private static Optional<HttpMethod> parseHttpMethod(String method) {
        if (method == null || method.isBlank()) {
            return Optional.empty();
        }

        try {
            return Optional.of(HttpMethod.valueOf(method.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private static void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidPostmanCollectionException("Postman collection file is required");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidPostmanCollectionException("Postman collection file exceeds maximum allowed size");
        }

        if (!isJsonFile(file)) {
            throw new InvalidPostmanCollectionException("Postman collection must be a JSON file");
        }
    }

    private static boolean isJsonFile(MultipartFile file) {
        String filename = file.getOriginalFilename();
        if (filename != null && filename.toLowerCase(Locale.ROOT).endsWith(".json")) {
            return true;
        }

        String contentType = file.getContentType();
        return contentType != null && contentType.toLowerCase(Locale.ROOT).contains("json");
    }

    private static byte[] readFileBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new InvalidPostmanCollectionException("Failed to read Postman collection file", ex);
        }
    }
}
