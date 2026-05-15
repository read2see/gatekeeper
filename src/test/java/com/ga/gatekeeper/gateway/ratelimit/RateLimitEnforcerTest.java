package com.ga.gatekeeper.gateway.ratelimit;

import com.ga.gatekeeper.gateway.exception.RateLimitExceededGatewayException;
import com.ga.gatekeeper.model.ApiRateLimitPolicy;
import com.ga.gatekeeper.model.RateLimitWindowUnit;
import com.ga.gatekeeper.repository.ApiRateLimitPolicyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitEnforcerTest {

    @Mock
    private ApiRateLimitPolicyRepository policyRepository;

    @Mock
    private RateLimitCounterStore counterStore;

    private RateLimitEnforcer enforcer;

    private final UUID apiKeyId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        enforcer = new RateLimitEnforcer(policyRepository, counterStore);
    }

    @Test
    @DisplayName("Should allow requests when no active policy exists")
    void shouldAllowWhenNoPolicy() {
        when(policyRepository.findByApiKey_IdAndActiveTrue(apiKeyId)).thenReturn(Optional.empty());

        RateLimitDecision decision = enforcer.evaluate(apiKeyId);

        assertThat(decision.allowed()).isTrue();
        assertThat(decision.retryAfterSeconds()).isZero();
        verify(counterStore, never()).incrementAndGet(any(), any());
    }

    @Test
    @DisplayName("Should allow requests when policy lookup returns empty for inactive policy")
    void shouldAllowWhenPolicyInactive() {
        when(policyRepository.findByApiKey_IdAndActiveTrue(apiKeyId)).thenReturn(Optional.empty());

        assertThatCode(() -> enforcer.enforce(apiKeyId)).doesNotThrowAnyException();
        verify(counterStore, never()).incrementAndGet(any(), any());
    }

    @Test
    @DisplayName("Should align window start to fixed-window bucket boundary")
    void shouldAlignWindowStartToBucketBoundary() {
        ApiRateLimitPolicy policy = policy(2, RateLimitWindowUnit.MINUTES, 1);
        when(policyRepository.findByApiKey_IdAndActiveTrue(apiKeyId)).thenReturn(Optional.of(policy));
        when(counterStore.incrementAndGet(eq(apiKeyId), any())).thenReturn(1);

        enforcer.evaluate(apiKeyId);

        ArgumentCaptor<Instant> windowStartCaptor = ArgumentCaptor.forClass(Instant.class);
        verify(counterStore).incrementAndGet(eq(apiKeyId), windowStartCaptor.capture());

        long durationSeconds = 60;
        long windowStartEpoch = windowStartCaptor.getValue().getEpochSecond();
        assertThat(windowStartEpoch % durationSeconds).isZero();
    }

    @Test
    @DisplayName("Should allow requests up to the configured limit")
    void shouldAllowRequestsUpToLimit() {
        ApiRateLimitPolicy policy = policy(2, RateLimitWindowUnit.MINUTES, 1);
        when(policyRepository.findByApiKey_IdAndActiveTrue(apiKeyId)).thenReturn(Optional.of(policy));
        when(counterStore.incrementAndGet(eq(apiKeyId), any())).thenReturn(1, 2);

        RateLimitDecision first = enforcer.evaluate(apiKeyId);
        RateLimitDecision second = enforcer.evaluate(apiKeyId);

        assertThat(first.allowed()).isTrue();
        assertThat(second.allowed()).isTrue();
    }

    @Test
    @DisplayName("Should deny requests that exceed the configured limit")
    void shouldDenyWhenLimitExceeded() {
        ApiRateLimitPolicy policy = policy(2, RateLimitWindowUnit.MINUTES, 1);
        when(policyRepository.findByApiKey_IdAndActiveTrue(apiKeyId)).thenReturn(Optional.of(policy));
        when(counterStore.incrementAndGet(eq(apiKeyId), any())).thenReturn(3);

        RateLimitDecision decision = enforcer.evaluate(apiKeyId);

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.retryAfterSeconds()).isBetween(1, 60);
    }

    @Test
    @DisplayName("Should throw rate limit exceeded exception when enforce denies request")
    void shouldThrowWhenEnforceDenies() {
        ApiRateLimitPolicy policy = policy(1, RateLimitWindowUnit.SECONDS, 30);
        when(policyRepository.findByApiKey_IdAndActiveTrue(apiKeyId)).thenReturn(Optional.of(policy));
        when(counterStore.incrementAndGet(eq(apiKeyId), any())).thenReturn(2);

        assertThatThrownBy(() -> enforcer.enforce(apiKeyId))
                .isInstanceOf(RateLimitExceededGatewayException.class)
                .satisfies(ex -> {
                    RateLimitExceededGatewayException rateLimitEx = (RateLimitExceededGatewayException) ex;
                    assertThat(rateLimitEx.getCode()).isEqualTo("rate_limit_exceeded");
                    assertThat(rateLimitEx.getHttpStatus()).isEqualTo(429);
                    assertThat(rateLimitEx.getRetryAfterSeconds()).isBetween(1, 30);
                });
    }

    private static ApiRateLimitPolicy policy(int requestLimit, RateLimitWindowUnit windowUnit, int windowSize) {
        ApiRateLimitPolicy policy = new ApiRateLimitPolicy();
        policy.setRequestLimit(requestLimit);
        policy.setWindowUnit(windowUnit);
        policy.setWindowSize(windowSize);
        policy.setActive(true);
        return policy;
    }
}
