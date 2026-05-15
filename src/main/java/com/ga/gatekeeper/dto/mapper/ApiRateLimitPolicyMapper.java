package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.ratelimit.ApiRateLimitPolicyResponse;
import com.ga.gatekeeper.model.ApiRateLimitPolicy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ApiRateLimitPolicyMapper {

    @Mapping(target = "apiKeyId", source = "apiKey.id")
    ApiRateLimitPolicyResponse toApiRateLimitPolicyResponse(ApiRateLimitPolicy policy);
}
