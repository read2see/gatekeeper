package com.ga.gatekeeper.exception;

public class SelfReactivationForbiddenException extends RuntimeException {

    public SelfReactivationForbiddenException() {
        super("Self-reactivation requires admin assistance");
    }
}
