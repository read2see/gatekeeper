package com.ga.gatekeeper.imports.postman;

public record ParsedPostmanRequest(
        String name,
        String method,
        PostmanUrl url
) {
}
