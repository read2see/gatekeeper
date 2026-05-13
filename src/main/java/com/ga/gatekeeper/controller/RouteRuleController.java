package com.ga.gatekeeper.controller;

import com.ga.gatekeeper.dto.mapper.RouteRuleMapper;
import com.ga.gatekeeper.dto.request.route.CreateRouteRuleRequest;
import com.ga.gatekeeper.dto.request.route.UpdateRouteRuleRequest;
import com.ga.gatekeeper.dto.request.route.UpdateRouteRuleStatusRequest;
import com.ga.gatekeeper.dto.response.ApiResponse;
import com.ga.gatekeeper.dto.response.ListResponse;
import com.ga.gatekeeper.dto.response.route.RouteRuleResponse;
import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.service.RouteRuleService;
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
@RequestMapping("/api/organizations/{organizationId}/services/{serviceId}/route-rules")
public class RouteRuleController {

    private final RouteRuleService routeRuleService;
    private final RouteRuleMapper routeRuleMapper;

    public RouteRuleController(RouteRuleService routeRuleService, RouteRuleMapper routeRuleMapper) {
        this.routeRuleService = routeRuleService;
        this.routeRuleMapper = routeRuleMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RouteRuleResponse create(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @Valid @RequestBody CreateRouteRuleRequest request
    ) {
        return routeRuleMapper.toRouteRuleResponse(routeRuleService.create(
                organizationId,
                serviceId,
                request.method(),
                request.pathPattern(),
                request.requiredScope()
        ));
    }

    @GetMapping
    public ApiResponse<ListResponse<RouteRuleResponse>> list(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @RequestParam(required = false) UUID id,
            @RequestParam(required = false) HttpMethod method,
            @RequestParam(required = false) String pathPattern,
            @RequestParam(required = false) String requiredScope,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return Responses.ok(routeRuleService.list(
                organizationId,
                serviceId,
                pageable,
                id,
                method,
                pathPattern,
                requiredScope,
                active,
                search
        ));
    }

    @GetMapping("/{routeRuleId}")
    public RouteRuleResponse get(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID routeRuleId
    ) {
        return routeRuleMapper.toRouteRuleResponse(
                routeRuleService.get(organizationId, serviceId, routeRuleId)
        );
    }

    @PatchMapping("/{routeRuleId}")
    public RouteRuleResponse update(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID routeRuleId,
            @Valid @RequestBody UpdateRouteRuleRequest request
    ) {
        return routeRuleMapper.toRouteRuleResponse(routeRuleService.update(
                organizationId,
                serviceId,
                routeRuleId,
                request.method(),
                request.pathPattern(),
                request.requiredScope(),
                request.active()
        ));
    }

    @PatchMapping("/{routeRuleId}/status")
    public RouteRuleResponse updateStatus(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID routeRuleId,
            @Valid @RequestBody UpdateRouteRuleStatusRequest request
    ) {
        return routeRuleMapper.toRouteRuleResponse(routeRuleService.updateStatus(
                organizationId,
                serviceId,
                routeRuleId,
                request.active()
        ));
    }

    @DeleteMapping("/{routeRuleId}")
    public RouteRuleResponse delete(
            @PathVariable UUID organizationId,
            @PathVariable UUID serviceId,
            @PathVariable UUID routeRuleId
    ) {
        return routeRuleMapper.toRouteRuleResponse(
                routeRuleService.delete(organizationId, serviceId, routeRuleId)
        );
    }
}
