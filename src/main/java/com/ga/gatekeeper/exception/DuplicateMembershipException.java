package com.ga.gatekeeper.exception;

public class DuplicateMembershipException extends RuntimeException {

    public DuplicateMembershipException() {
        super("User is already a member of this organization");
    }
}
