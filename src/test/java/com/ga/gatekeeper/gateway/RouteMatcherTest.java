package com.ga.gatekeeper.gateway;

import com.ga.gatekeeper.model.HttpMethod;
import com.ga.gatekeeper.model.RouteRule;
import com.ga.gatekeeper.repository.RouteRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RouteMatcherTest {

    @Mock
    private RouteRuleRepository routeRuleRepository;

    private RouteMatcher routeMatcher;

    private final UUID apiServiceId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        routeMatcher = new RouteMatcher(routeRuleRepository);
    }

    @Test
    @DisplayName("Should match exact upstream path and HTTP method")
    void shouldMatchExactPathAndMethod() {
        RouteRule rule = rule(HttpMethod.GET, "/health", "health.read");
        when(routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId)).thenReturn(List.of(rule));

        Optional<RouteRule> match = routeMatcher.match(apiServiceId, HttpMethod.GET, "/health");

        assertThat(match).contains(rule);
    }

    @Test
    @DisplayName("Should match single-segment wildcard patterns")
    void shouldMatchSingleSegmentWildcard() {
        RouteRule rule = rule(HttpMethod.GET, "/users/*", "users.read");
        when(routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId)).thenReturn(List.of(rule));

        Optional<RouteRule> match = routeMatcher.match(apiServiceId, HttpMethod.GET, "/users/123");

        assertThat(match).contains(rule);
    }

    @Test
    @DisplayName("Should match multi-segment wildcard patterns")
    void shouldMatchMultiSegmentWildcard() {
        RouteRule rule = rule(HttpMethod.GET, "/v1/**", "api.read");
        when(routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId)).thenReturn(List.of(rule));

        Optional<RouteRule> match = routeMatcher.match(apiServiceId, HttpMethod.GET, "/v1/transactions/123");

        assertThat(match).contains(rule);
    }

    @Test
    @DisplayName("Should prefer the most specific matching path pattern")
    void shouldPreferMostSpecificPattern() {
        RouteRule broadRule = rule(HttpMethod.GET, "/v1/**", "api.read");
        RouteRule specificRule = rule(HttpMethod.GET, "/v1/orders/**", "orders.read");
        when(routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId))
                .thenReturn(List.of(broadRule, specificRule));

        Optional<RouteRule> match = routeMatcher.match(apiServiceId, HttpMethod.GET, "/v1/orders/42");

        assertThat(match).contains(specificRule);
    }

    @Test
    @DisplayName("Should prefer explicit HTTP method over ANY when patterns tie")
    void shouldPreferExplicitMethodOverAny() {
        RouteRule anyMethodRule = rule(HttpMethod.ANY, "/api/resource", "resource.any");
        RouteRule getMethodRule = rule(HttpMethod.GET, "/api/resource", "resource.read");
        when(routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId))
                .thenReturn(List.of(anyMethodRule, getMethodRule));

        Optional<RouteRule> match = routeMatcher.match(apiServiceId, HttpMethod.GET, "/api/resource");

        assertThat(match).contains(getMethodRule);
    }

    @Test
    @DisplayName("Should match ANY method rule for non-GET verbs")
    void shouldMatchAnyMethodRule() {
        RouteRule anyMethodRule = rule(HttpMethod.ANY, "/webhooks/**", "webhooks.write");
        when(routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId)).thenReturn(List.of(anyMethodRule));

        Optional<RouteRule> match = routeMatcher.match(apiServiceId, HttpMethod.POST, "/webhooks/stripe");

        assertThat(match).contains(anyMethodRule);
    }

    @Test
    @DisplayName("Should reject requests with non-matching HTTP method")
    void shouldRejectNonMatchingMethod() {
        RouteRule rule = rule(HttpMethod.POST, "/orders", "orders.write");
        when(routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId)).thenReturn(List.of(rule));

        Optional<RouteRule> match = routeMatcher.match(apiServiceId, HttpMethod.GET, "/orders");

        assertThat(match).isEmpty();
    }

    @Test
    @DisplayName("Should return empty when no path pattern matches")
    void shouldReturnEmptyWhenNoPathMatches() {
        RouteRule rule = rule(HttpMethod.GET, "/orders/**", "orders.read");
        when(routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId)).thenReturn(List.of(rule));

        Optional<RouteRule> match = routeMatcher.match(apiServiceId, HttpMethod.GET, "/customers/1");

        assertThat(match).isEmpty();
    }

    @Test
    @DisplayName("Should return empty when service has no active route rules")
    void shouldReturnEmptyWhenNoActiveRules() {
        when(routeRuleRepository.findByApiServiceIdAndActiveTrue(apiServiceId)).thenReturn(List.of());

        Optional<RouteRule> match = routeMatcher.match(apiServiceId, HttpMethod.GET, "/health");

        assertThat(match).isEmpty();
    }

    private static RouteRule rule(HttpMethod method, String pathPattern, String requiredScope) {
        RouteRule routeRule = new RouteRule();
        routeRule.setId(UUID.randomUUID());
        routeRule.setMethod(method);
        routeRule.setPathPattern(pathPattern);
        routeRule.setRequiredScope(requiredScope);
        routeRule.setActive(true);
        return routeRule;
    }
}
