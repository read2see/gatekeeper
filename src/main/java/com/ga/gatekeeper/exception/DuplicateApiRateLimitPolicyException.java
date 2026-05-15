package com.ga.gatekeeper.exception;

public class DuplicateApiRateLimitPolicyException extends RuntimeException {

    public DuplicateApiRateLimitPolicyException() {
        super("A rate limit policy already exists for this API key");
    }
}
