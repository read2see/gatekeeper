package com.ga.gatekeeper.dto;

import com.ga.gatekeeper.dto.request.auth.RegisterRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ConstraintViolation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

public class RegisterRequestValidationTest {

    private static Validator validator;

    @BeforeAll
    static void setUp() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    @DisplayName("Should reject blank email")
    void shouldRejectBlankEmail() {
        RegisterRequest request = new RegisterRequest("", "passwordpass", "tester");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "email")).isTrue();
    }

    @Test
    @DisplayName("Should reject invalid email format")
    void shouldRejectInvalidEmail() {
        RegisterRequest request = new RegisterRequest("invalid-email", "passwordpass", "tester");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "email")).isTrue();
    }

    @Test
    @DisplayName("Should reject weak password")
    void shouldRejectWeakPassword() {
        RegisterRequest request = new RegisterRequest("test@example.com", "short", "tester");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "password")).isTrue();
    }

    @Test
    @DisplayName("Should reject blank password")
    void shouldRejectBlankPassword() {
        RegisterRequest request = new RegisterRequest("test@example.com", "", "tester");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "password")).isTrue();
    }

    @Test
    @DisplayName("Should reject blank fullName")
    void shouldRejectBlankName() {
        RegisterRequest request = new RegisterRequest("test@example.com", "passwordpass", "");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "fullName")).isTrue();
    }

    @Test
    @DisplayName("Should accept valid registeration request")
    void shouldAcceptValidRegisterationRequest() {
        RegisterRequest request = new RegisterRequest("test@example.com", "Passwordpass123!", "tester");

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    private static boolean hasViolationFor(Set<ConstraintViolation<RegisterRequest>> violations, String field){
        return violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals(field));
    }
}
