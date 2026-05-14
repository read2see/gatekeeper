package com.ga.gatekeeper.security;

import com.ga.gatekeeper.gateway.dto.GatewayErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
public class GatewayAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final GatewayErrorResponse UNAUTHORIZED_RESPONSE =
            new GatewayErrorResponse("invalid_api_key", "Invalid or missing API key");

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(toJson(UNAUTHORIZED_RESPONSE));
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
