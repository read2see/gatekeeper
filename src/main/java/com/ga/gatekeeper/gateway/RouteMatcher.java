package com.ga.gatekeeper.gateway;

import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.RouteRule;
import com.ga.gatekeeper.repository.RouteRuleRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class RouteMatcher {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final RouteRuleRepository routeRuleRepository;

    public RouteMatcher(RouteRuleRepository routeRuleRepository) {
        this.routeRuleRepository = routeRuleRepository;
    }

    public Optional<RouteRule> match(UUID apiServiceId, HttpMethod method, String upstreamPath) {
        List<RouteRule> activeRules = routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId);

        return activeRules.stream()
                .filter(rule -> methodMatches(rule.getMethod(), method))
                .filter(rule -> PATH_MATCHER.match(rule.getPathPattern(), upstreamPath))
                .max(Comparator
                        .comparingInt((RouteRule rule) -> rule.getPathPattern().length())
                        .thenComparing(rule -> rule.getMethod() != HttpMethod.ANY));
    }

    private static boolean methodMatches(HttpMethod ruleMethod, HttpMethod requestMethod) {
        return ruleMethod == HttpMethod.ANY || ruleMethod == requestMethod;
    }
}
