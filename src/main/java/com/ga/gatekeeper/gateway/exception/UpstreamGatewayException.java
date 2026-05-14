package com.ga.gatekeeper.gateway.exception;

public class UpstreamGatewayException extends GatewayException {

    public UpstreamGatewayException(int httpStatus, String message) {
        super("upstream_error", message, httpStatus);
    }

    public static UpstreamGatewayException gatewayTimeout() {
        return new UpstreamGatewayException(504, "Upstream request timed out");
    }

    public static UpstreamGatewayException badGateway() {
        return new UpstreamGatewayException(502, "Failed to reach upstream service");
    }
}
