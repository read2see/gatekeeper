package com.ga.gatekeeper.gateway.exception;

import com.ga.gatekeeper.gateway.GatewayProxyController;
import com.ga.gatekeeper.gateway.dto.GatewayErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestControllerAdvice(basePackageClasses = GatewayProxyController.class)
public class GatewayExceptionHandler {

    @ExceptionHandler(GatewayException.class)
    public void handleGatewayException(GatewayException ex, HttpServletResponse response) throws IOException {
        if (ex instanceof RateLimitExceededGatewayException rateLimitEx) {
            response.setHeader("Retry-After", String.valueOf(rateLimitEx.getRetryAfterSeconds()));
        }
        writeError(response, ex.getHttpStatus(), new GatewayErrorResponse(ex.getCode(), ex.getMessage()));
    }

    private static void writeError(
            HttpServletResponse response,
            int status,
            GatewayErrorResponse body
    ) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(toJson(body));
    }

    private static String toJson(GatewayErrorResponse body) {
        return "{\"code\":\"" + escapeJson(body.code()) + "\",\"message\":\""
                + escapeJson(body.message()) + "\"}";
    }

    private static String escapeJson(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }
}
