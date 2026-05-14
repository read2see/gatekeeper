package com.ga.gatekeeper.gateway.exception;

public class AccessDeniedGatewayException extends GatewayException {

    public AccessDeniedGatewayException() {
        super("access_denied", "API key is not authorized for this service", 403);
    }
}
