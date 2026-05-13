package com.ga.gatekeeper.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
    Instant timestamp,
    int status,
    T data
) {
    public static <T> ApiResponse<T> of(int status, T data) {
        return new ApiResponse<>(Instant.now(), status, data);
    }
}
