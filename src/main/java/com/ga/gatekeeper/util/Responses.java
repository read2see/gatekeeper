package com.ga.gatekeeper.util;

import com.ga.gatekeeper.dto.response.ApiResponse;
import org.springframework.http.HttpStatus;

public final class Responses {

    private Responses() {
    }

    public static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.of(HttpStatus.OK.value(), data);
    }
}
