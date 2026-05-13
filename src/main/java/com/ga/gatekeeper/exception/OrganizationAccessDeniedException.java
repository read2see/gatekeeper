package com.ga.gatekeeper.exception;

public class OrganizationAccessDeniedException extends RuntimeException {

    public OrganizationAccessDeniedException() {
        super("You do not have access to this organization");
    }
}
