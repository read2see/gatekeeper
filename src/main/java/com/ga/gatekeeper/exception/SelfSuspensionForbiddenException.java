package com.ga.gatekeeper.exception;

public class SelfSuspensionForbiddenException extends RuntimeException {

    public SelfSuspensionForbiddenException() {
        super("You cannot suspend or delete your own account");
    }
}
