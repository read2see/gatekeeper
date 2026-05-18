package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.usagelog.PlatformUsageLogResponse;
import com.ga.gatekeeper.dto.response.usagelog.UsageLogResponse;
import com.ga.gatekeeper.model.UsageLog;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface UsageLogMapper {

    @Mapping(target = "serviceId", source = "apiService.id")
    @Mapping(target = "serviceName", source = "apiService.name")
    @Mapping(target = "consumerId", source = "apiConsumer.id")
    @Mapping(target = "consumerName", source = "apiConsumer.name")
    @Mapping(target = "apiKeyId", source = "apiKey.id")
    @Mapping(target = "apiKeyName", source = "apiKey.name")
    UsageLogResponse toUsageLogResponse(UsageLog usageLog);

    List<UsageLogResponse> toUsageLogResponses(List<UsageLog> usageLogs);

    @Mapping(target = "organizationId", source = "organization.id")
    @Mapping(target = "organizationName", source = "organization.name")
    @Mapping(target = "serviceId", source = "apiService.id")
    @Mapping(target = "serviceName", source = "apiService.name")
    @Mapping(target = "consumerId", source = "apiConsumer.id")
    @Mapping(target = "consumerName", source = "apiConsumer.name")
    @Mapping(target = "apiKeyId", source = "apiKey.id")
    @Mapping(target = "apiKeyName", source = "apiKey.name")
    PlatformUsageLogResponse toPlatformUsageLogResponse(UsageLog usageLog);

    List<PlatformUsageLogResponse> toPlatformUsageLogResponses(List<UsageLog> usageLogs);
}
