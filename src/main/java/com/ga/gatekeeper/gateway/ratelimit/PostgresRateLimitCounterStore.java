package com.ga.gatekeeper.gateway.ratelimit;

import com.ga.gatekeeper.repository.RateLimitCounterRepository;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Component
@Primary
public class PostgresRateLimitCounterStore implements RateLimitCounterStore {

    private final RateLimitCounterRepository counterRepository;

    public PostgresRateLimitCounterStore(RateLimitCounterRepository counterRepository) {
        this.counterRepository = counterRepository;
    }

    @Override
    @Transactional
    public int incrementAndGet(UUID apiKeyId, Instant windowStart) {
        Integer count = counterRepository.incrementAndGet(apiKeyId, windowStart);
        if (count == null) {
            throw new IllegalStateException("Rate limit counter increment returned no count");
        }
        return count;
    }
}
