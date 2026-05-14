package com.ga.gatekeeper.gateway.exception;

public class ServiceNotFoundGatewayException extends GatewayException {

    public ServiceNotFoundGatewayException() {
        super("service_not_found", "Organization or API service not found", 404);
    }
}
