package com.ga.gatekeeper.exception;

import com.ga.gatekeeper.model.ApiConsumerStatus;

public class InvalidConsumerStatusTransitionException extends RuntimeException {

    public InvalidConsumerStatusTransitionException(ApiConsumerStatus currentStatus, ApiConsumerStatus targetStatus) {
        super("Invalid consumer status transition from " + currentStatus + " to " + targetStatus);
    }
}
