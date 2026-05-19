package com.ga.gatekeeper.exception;

public class InvalidPostmanCollectionException extends RuntimeException {

    public InvalidPostmanCollectionException(String message) {
        super(message);
    }

    public InvalidPostmanCollectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
