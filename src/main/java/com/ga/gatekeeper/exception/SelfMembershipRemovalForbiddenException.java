package com.ga.gatekeeper.exception;

public class SelfMembershipRemovalForbiddenException extends RuntimeException {

    public SelfMembershipRemovalForbiddenException() {
        super("You cannot remove your own membership");
    }
}
