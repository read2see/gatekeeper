package com.ga.gatekeeper.gateway.exception;

public class RateLimitExceededGatewayException extends GatewayException {

    private final int retryAfterSeconds;

    public RateLimitExceededGatewayException(int retryAfterSeconds) {
        super("rate_limit_exceeded", "Rate limit exceeded", 429);
        this.retryAfterSeconds = Math.max(retryAfterSeconds, 1);
    }

    public int getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
