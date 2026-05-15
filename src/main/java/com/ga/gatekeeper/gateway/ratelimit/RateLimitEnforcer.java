package com.ga.gatekeeper.gateway.ratelimit;

import com.ga.gatekeeper.gateway.exception.RateLimitExceededGatewayException;
import com.ga.gatekeeper.model.ApiRateLimitPolicy;
import com.ga.gatekeeper.repository.ApiRateLimitPolicyRepository;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class RateLimitEnforcer {

    private final ApiRateLimitPolicyRepository policyRepository;
    private final RateLimitCounterStore counterStore;

    public RateLimitEnforcer(
            ApiRateLimitPolicyRepository policyRepository,
            RateLimitCounterStore counterStore
    ) {
        this.policyRepository = policyRepository;
        this.counterStore = counterStore;
    }

    public void enforce(UUID apiKeyId) {
        RateLimitDecision decision = evaluate(apiKeyId);
        if (!decision.allowed()) {
            throw new RateLimitExceededGatewayException(decision.retryAfterSeconds());
        }
    }

    RateLimitDecision evaluate(UUID apiKeyId) {
        return policyRepository.findByApiKey_IdAndActiveTrue(apiKeyId)
                .map(policy -> evaluatePolicy(apiKeyId, policy))
                .orElseGet(() -> new RateLimitDecision(true, 0));
    }

    private RateLimitDecision evaluatePolicy(UUID apiKeyId, ApiRateLimitPolicy policy) {
        Instant now = Instant.now();
        long nowEpoch = now.getEpochSecond();
        long durationSeconds = (long) policy.getWindowSize() * policy.getWindowUnit().toDuration().getSeconds();
        long windowStartEpoch = (nowEpoch / durationSeconds) * durationSeconds;
        Instant windowStart = Instant.ofEpochSecond(windowStartEpoch);
        int retryAfterSeconds = (int) (durationSeconds - (nowEpoch - windowStartEpoch));

        int count = counterStore.incrementAndGet(apiKeyId, windowStart);
        if (count <= policy.getRequestLimit()) {
            return new RateLimitDecision(true, 0);
        }
        return new RateLimitDecision(false, retryAfterSeconds);
    }
}
