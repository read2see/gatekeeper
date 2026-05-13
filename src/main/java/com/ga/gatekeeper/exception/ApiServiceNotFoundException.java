package com.ga.gatekeeper.exception;

public class ApiServiceNotFoundException extends RuntimeException {

    public ApiServiceNotFoundException() {
        super("API service not found");
    }
}
