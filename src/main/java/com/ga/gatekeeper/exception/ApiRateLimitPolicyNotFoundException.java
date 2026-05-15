package com.ga.gatekeeper.exception;

public class ApiRateLimitPolicyNotFoundException extends RuntimeException {

    public ApiRateLimitPolicyNotFoundException() {
        super("Rate limit policy not found");
    }
}
