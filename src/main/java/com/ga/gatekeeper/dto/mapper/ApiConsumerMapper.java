package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.consumer.ApiConsumerResponse;
import com.ga.gatekeeper.dto.response.consumer.ApiConsumerSummaryResponse;
import com.ga.gatekeeper.model.ApiConsumer;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface ApiConsumerMapper {

    ApiConsumerResponse toApiConsumerResponse(ApiConsumer apiConsumer);

    ApiConsumerSummaryResponse toApiConsumerSummaryResponse(ApiConsumer apiConsumer);

    List<ApiConsumerSummaryResponse> toApiConsumerSummaryResponses(List<ApiConsumer> apiConsumers);
}
