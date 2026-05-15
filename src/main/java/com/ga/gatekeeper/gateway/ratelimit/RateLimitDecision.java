package com.ga.gatekeeper.gateway.ratelimit;

public record RateLimitDecision(boolean allowed, int retryAfterSeconds) {
}
