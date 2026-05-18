package com.ga.gatekeeper.exception;

public class PlatformRoleAssignmentNotFoundException extends RuntimeException {

    public PlatformRoleAssignmentNotFoundException() {
        super("Platform role assignment not found");
    }
}
