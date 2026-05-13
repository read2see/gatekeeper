package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.service.ApiServiceResponse;
import com.ga.gatekeeper.dto.response.service.ApiServiceSummaryResponse;
import com.ga.gatekeeper.model.ApiService;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ApiServiceMapper {

    @Mapping(target = "hasInternalSecret", expression = "java(hasInternalSecret(apiService))")
    ApiServiceResponse toApiServiceResponse(ApiService apiService);

    @Mapping(target = "hasInternalSecret", expression = "java(hasInternalSecret(apiService))")
    ApiServiceSummaryResponse toApiServiceSummaryResponse(ApiService apiService);

    List<ApiServiceSummaryResponse> toApiServiceSummaryResponses(List<ApiService> apiServices);

    default boolean hasInternalSecret(ApiService apiService) {
        String encrypted = apiService.getEncryptedInternalSecret();
        return encrypted != null && !encrypted.isBlank();
    }
}
