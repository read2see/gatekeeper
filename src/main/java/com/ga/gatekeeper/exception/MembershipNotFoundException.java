package com.ga.gatekeeper.exception;

public class MembershipNotFoundException extends RuntimeException {

    public MembershipNotFoundException() {
        super("Membership not found");
    }
}
