package com.ga.gatekeeper.exception;

import com.ga.gatekeeper.model.ApiKeyStatus;

public class InvalidApiKeyStatusTransitionException extends RuntimeException {

    public InvalidApiKeyStatusTransitionException(ApiKeyStatus currentStatus, ApiKeyStatus targetStatus) {
        super("Invalid API key status transition from " + currentStatus + " to " + targetStatus);
    }
}
