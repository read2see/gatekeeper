package com.ga.gatekeeper.gateway.ratelimit;

import java.time.Instant;
import java.util.UUID;

public interface RateLimitCounterStore {

    /** Atomically increment and return the new count for this key/window. */
    int incrementAndGet(UUID apiKeyId, Instant windowStart);
}
