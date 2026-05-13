package com.ga.gatekeeper.dto.mapper;

import com.ga.gatekeeper.dto.response.route.RouteRuleResponse;
import com.ga.gatekeeper.model.RouteRule;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface RouteRuleMapper {

    RouteRuleResponse toRouteRuleResponse(RouteRule routeRule);

    List<RouteRuleResponse> toRouteRuleResponses(List<RouteRule> routeRules);
}
