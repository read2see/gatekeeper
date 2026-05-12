package com.ga.gatekeeper.exception;

public class ExpiredTokenException extends RuntimeException {

    public ExpiredTokenException() {
        super("Token has expired");
    }
}
