package com.ga.gatekeeper.exception;

public class ApiConsumerNotFoundException extends RuntimeException {

    public ApiConsumerNotFoundException() {
        super("API consumer not found");
    }
}
