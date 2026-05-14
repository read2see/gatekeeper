package com.ga.gatekeeper.gateway.exception;

public class RouteNotFoundGatewayException extends GatewayException {

    public RouteNotFoundGatewayException() {
        super("route_not_found", "No matching route for this request", 404);
    }
}
