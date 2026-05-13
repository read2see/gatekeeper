package com.ga.gatekeeper.exception;

import com.ga.gatekeeper.model.ApiServiceStatus;

public class InvalidServiceStatusTransitionException extends RuntimeException {

    public InvalidServiceStatusTransitionException(ApiServiceStatus currentStatus, ApiServiceStatus targetStatus) {
        super("Invalid service status transition from " + currentStatus + " to " + targetStatus);
    }
}
