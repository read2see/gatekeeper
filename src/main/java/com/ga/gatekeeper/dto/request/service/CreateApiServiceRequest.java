package com.ga.gatekeeper.dto.request.service;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateApiServiceRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 255, message = "Name must be at most 255 characters")
        String name,

        @Size(max = 255, message = "Slug must be at most 255 characters")
        String slug,

        @NotBlank(message = "Base URL is required")
        @Size(max = 2048, message = "Base URL must be at most 2048 characters")
        String baseUrl,

        @Size(max = 255, message = "Internal auth header name must be at most 255 characters")
        String internalAuthHeaderName,

        @Size(max = 4096, message = "Internal secret must be at most 4096 characters")
        String internalSecret
) {
}
