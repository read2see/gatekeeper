package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.apikey.ApiKeyResponse;
import com.ga.gatekeeper.dto.response.apikey.CreateApiKeyResponse;
import com.ga.gatekeeper.model.ApiKey;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Mapper(componentModel = "spring")
public interface ApiKeyMapper {

    @Mapping(target = "scopes", expression = "java(parseScopes(apiKey.getScopes()))")
    ApiKeyResponse toApiKeyResponse(ApiKey apiKey);

    @Mapping(target = "scopes", expression = "java(parseScopes(apiKey.getScopes()))")
    @Mapping(target = "key", source = "rawKey")
    CreateApiKeyResponse toCreateApiKeyResponse(ApiKey apiKey, String rawKey);

    List<ApiKeyResponse> toApiKeyResponses(List<ApiKey> apiKeys);

    default List<String> parseScopes(String scopes) {
        if (scopes == null || scopes.isBlank()) {
            return Collections.emptyList();
        }
        return Arrays.stream(scopes.split(","))
                .map(String::trim)
                .filter(scope -> !scope.isEmpty())
                .toList();
    }
}
