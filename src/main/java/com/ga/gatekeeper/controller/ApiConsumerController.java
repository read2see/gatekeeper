package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.mapper.ApiConsumerMapper;
import com.ga.gatekeeper.dto.request.consumer.CreateApiConsumerRequest;
import com.ga.gatekeeper.dto.request.consumer.UpdateApiConsumerRequest;
import com.ga.gatekeeper.dto.request.consumer.UpdateApiConsumerStatusRequest;
import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.consumer.ApiConsumerResponse;
import com.ga.gatekeeper.dto.response.consumer.ApiConsumerSummaryResponse;
import com.ga.gatekeeper.model.ApiConsumerStatus;
import com.ga.gatekeeper.model.ApiConsumerType;
import com.ga.gatekeeper.service.ApiConsumerService;
import com.ga.gatekeeper.util.Responses;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/organizations/{organizationId}/consumers")
public class ApiConsumerController {

    private final ApiConsumerService apiConsumerService;
    private final ApiConsumerMapper apiConsumerMapper;

    public ApiConsumerController(ApiConsumerService apiConsumerService, ApiConsumerMapper apiConsumerMapper) {
        this.apiConsumerService = apiConsumerService;
        this.apiConsumerMapper = apiConsumerMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiConsumerResponse create(
            @PathVariable UUID organizationId,
            @Valid @RequestBody CreateApiConsumerRequest request
    ) {
        return apiConsumerMapper.toApiConsumerResponse(apiConsumerService.create(
                organizationId,
                request.name(),
                request.type()
        ));
    }

    @GetMapping
    public ApiResponse<ListResponse<ApiConsumerSummaryResponse>> list(
            @PathVariable UUID organizationId,
            @RequestParam(required = false) UUID id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) ApiConsumerType type,
            @RequestParam(required = false) ApiConsumerStatus status,
            @RequestParam(name = "include_archived", defaultValue = "false") boolean includeArchived,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return Responses.ok(apiConsumerService.list(
                organizationId,
                pageable,
                id,
                name,
                type,
                status,
                includeArchived,
                search
        ));
    }

    @GetMapping("/{consumerId}")
    public ApiConsumerResponse get(
            @PathVariable UUID organizationId,
            @PathVariable UUID consumerId
    ) {
        return apiConsumerMapper.toApiConsumerResponse(apiConsumerService.get(organizationId, consumerId));
    }

    @PatchMapping("/{consumerId}")
    public ApiConsumerResponse update(
            @PathVariable UUID organizationId,
            @PathVariable UUID consumerId,
            @Valid @RequestBody UpdateApiConsumerRequest request
    ) {
        return apiConsumerMapper.toApiConsumerResponse(apiConsumerService.update(
                organizationId,
                consumerId,
                request.name(),
                request.type()
        ));
    }

    @PatchMapping("/{consumerId}/status")
    public ApiConsumerResponse updateStatus(
            @PathVariable UUID organizationId,
            @PathVariable UUID consumerId,
            @Valid @RequestBody UpdateApiConsumerStatusRequest request
    ) {
        return apiConsumerMapper.toApiConsumerResponse(
                apiConsumerService.updateStatus(organizationId, consumerId, request.status())
        );
    }

    @DeleteMapping("/{consumerId}")
    public ApiConsumerResponse delete(
            @PathVariable UUID organizationId,
            @PathVariable UUID consumerId
    ) {
        return apiConsumerMapper.toApiConsumerResponse(apiConsumerService.delete(organizationId, consumerId));
    }
}
