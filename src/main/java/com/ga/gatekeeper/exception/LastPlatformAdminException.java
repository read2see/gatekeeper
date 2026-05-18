package com.ga.gatekeeper.exception;

public class LastPlatformAdminException extends RuntimeException {

    public LastPlatformAdminException() {
        super("Cannot remove the last platform administrator");
    }
}
