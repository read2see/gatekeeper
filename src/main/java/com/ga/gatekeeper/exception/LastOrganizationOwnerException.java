package com.ga.gatekeeper.exception;

public class LastOrganizationOwnerException extends RuntimeException {

    public LastOrganizationOwnerException() {
        super("Cannot remove or demote the last organization owner");
    }
}
