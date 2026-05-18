package com.ga.gatekeeper.dto.request.apikey;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateApiKeyScopesRequest(
        @NotEmpty(message = "At least one scope is required")
        List<@NotBlank(message = "Scope must not be blank")
                @Size(max = 255, message = "Scope must be at most 255 characters") String> scopes
) {
}
