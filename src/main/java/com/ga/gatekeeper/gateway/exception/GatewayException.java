package com.ga.gatekeeper.gateway.exception;

public abstract class GatewayException extends RuntimeException {

    private final String code;
    private final int httpStatus;

    protected GatewayException(String code, String message, int httpStatus) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public String getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
