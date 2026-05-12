package com.ga.gatekeeper.exception;

import com.ga.gatekeeper.dto.response.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/auth/change-password");
    }

    @Test
    @DisplayName("Should return field error on current_password for incorrect password")
    void shouldReturnFieldErrorForIncorrectPassword() {
        ResponseEntity<ErrorResponse> response = handler.handleIncorrectPassword(
                new IncorrectPasswordException(),
                request
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ErrorResponse body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.status()).isEqualTo(400);
        assertThat(body.message()).isEqualTo("Current password is incorrect");
        assertThat(body.fieldErrors()).containsEntry("current_password", "Current password is incorrect");
    }
}
