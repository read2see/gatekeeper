package com.ga.gatekeeper.exception;

public class DuplicateRouteRuleException extends RuntimeException {

    public DuplicateRouteRuleException(String method, String pathPattern) {
        super("Route rule already exists for method " + method + " and path pattern " + pathPattern);
    }
}
