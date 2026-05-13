package com.ga.gatekeeper.exception;

public class RouteRuleNotFoundException extends RuntimeException {

    public RouteRuleNotFoundException() {
        super("Route rule not found");
    }
}
