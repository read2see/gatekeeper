package com.ga.gatekeeper.gateway.exception;

public class ConsumerInactiveGatewayException extends GatewayException {

    public ConsumerInactiveGatewayException() {
        super("consumer_inactive", "API consumer is not active", 403);
    }
}
