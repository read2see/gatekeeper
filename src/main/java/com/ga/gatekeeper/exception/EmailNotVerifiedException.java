package com.ga.gatekeeper.exception;

public class EmailNotVerifiedException extends RuntimeException {

    public EmailNotVerifiedException() {
        super("Email must be verified before login");
    }
}
