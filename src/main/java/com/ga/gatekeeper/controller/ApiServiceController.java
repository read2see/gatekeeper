package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.mapper.ApiServiceMapper;
import com.ga.gatekeeper.dto.request.service.CreateApiServiceRequest;
import com.ga.gatekeeper.dto.request.service.UpdateApiServiceRequest;
import com.ga.gatekeeper.dto.request.service.UpdateApiServiceStatusRequest;
import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.service.ApiServiceResponse;
import com.ga.gatekeeper.dto.response.service.ApiServiceSummaryResponse;
import com.ga.gatekeeper.dto.response.service.PostmanImportResponse;
import com.ga.gatekeeper.model.ApiServiceStatus;
import com.ga.gatekeeper.service.ApiServiceService;
import com.ga.gatekeeper.service.PostmanImportService;
import com.ga.gatekeeper.util.Responses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@Validated
@RequestMapping("/api/organizations/{organizationId}/services")
public class ApiServiceController {

    private final ApiServiceService apiServiceService;
    private final ApiServiceMapper apiServiceMapper;
    private final PostmanImportService postmanImportService;

    public ApiServiceController(
            ApiServiceService apiServiceService,
            ApiServiceMapper apiServiceMapper,
            PostmanImportService postmanImportService
    ) {
        this.apiServiceService = apiServiceService;
        this.apiServiceMapper = apiServiceMapper;
        this.postmanImportService = postmanImportService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiServiceResponse create(
            @PathVariable UUID organizationId,
            @Valid @RequestBody CreateApiServiceRequest request
    ) {
        return apiServiceMapper.toApiServiceResponse(apiServiceService.create(
                organizationId,
                request.name(),
                request.slug(),
                request.baseUrl(),
                request.internalAuthHeaderName(),
                request.internalSecret()
        ));
    }

    @GetMapping
    public ApiResponse<ListResponse<ApiServiceSummaryResponse>> list(
            @PathVariable UUID organizationId,
            @RequestParam(required = false) UUID id,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String slug,
            @RequestParam(required = false) ApiServiceStatus status,
            @RequestParam(name = "include_archived", defaultValue = "false") boolean includeArchived,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return Responses.ok(apiServiceService.list(
                organizationId,
                pageable,
                id,
                name,
                slug,
                status,
                includeArchived,
                search
        ));
    }

    @GetMapping("/{serviceId}")
    public ApiServiceResponse get(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId
    ) {
        return apiServiceMapper.toApiServiceResponse(apiServiceService.get(organizationId, serviceId));
    }

    @PatchMapping("/{serviceId}")
    public ApiServiceResponse update(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @Valid @RequestBody UpdateApiServiceRequest request
    ) {
        return apiServiceMapper.toApiServiceResponse(apiServiceService.update(
                organizationId,
                serviceId,
                request.name(),
                request.slug(),
                request.baseUrl(),
                request.internalAuthHeaderName(),
                request.internalSecret()
        ));
    }

    @PatchMapping("/{serviceId}/status")
    public ApiServiceResponse updateStatus(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @Valid @RequestBody UpdateApiServiceStatusRequest request
    ) {
        return apiServiceMapper.toApiServiceResponse(
                apiServiceService.updateStatus(organizationId, serviceId, request.status())
        );
    }

    @DeleteMapping("/{serviceId}")
    public ApiServiceResponse delete(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId
    ) {
        return apiServiceMapper.toApiServiceResponse(apiServiceService.delete(organizationId, serviceId));
    }

    @PostMapping(value = "/import/postman", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PostmanImportResponse importPostman(
            @PathVariable UUID organizationId,
            @RequestPart("file") MultipartFile file,
            @RequestParam @NotBlank @Size(max = 255) String defaultRequiredScope,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String slug,
            @RequestParam(required = false) String baseUrl
    ) {
        return postmanImportService.importCollection(
                organizationId,
                file,
                defaultRequiredScope,
                serviceId,
                name,
                slug,
                baseUrl
        );
    }
}
