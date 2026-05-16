package com.ga.gatekeeper.exception;

public class UsageLogNotFoundException extends RuntimeException {

    public UsageLogNotFoundException() {
        super("Usage log not found");
    }
}
