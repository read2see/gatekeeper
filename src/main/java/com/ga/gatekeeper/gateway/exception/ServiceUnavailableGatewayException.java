package com.ga.gatekeeper.gateway.exception;

public class ServiceUnavailableGatewayException extends GatewayException {

    public ServiceUnavailableGatewayException() {
        super("service_unavailable", "API service is not available", 503);
    }
}
