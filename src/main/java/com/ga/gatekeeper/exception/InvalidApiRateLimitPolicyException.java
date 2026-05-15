package com.ga.gatekeeper.exception;

public class InvalidApiRateLimitPolicyException extends RuntimeException {

    public InvalidApiRateLimitPolicyException(String message) {
        super(message);
    }
}
