package com.ga.gatekeeper.gateway.dto;

public record GatewayErrorResponse(
        String code,
        String message
) {
}
