package com.ga.gatekeeper.gateway.exception;

public class InsufficientScopeGatewayException extends GatewayException {

    public InsufficientScopeGatewayException(String requiredScope) {
        super("insufficient_scope", "Missing required scope: " + requiredScope, 403);
    }
}
