package com.ga.gatekeeper.exception;

public class AlreadyUsedTokenException extends RuntimeException {

    public AlreadyUsedTokenException() {
        super("Token has already been used");
    }
}
