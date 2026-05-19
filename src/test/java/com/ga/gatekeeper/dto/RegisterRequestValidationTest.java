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
        RegisterRequest request = new RegisterRequest("", "passwordpass", "tester", null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "email")).isTrue();
    }

    @Test
    @DisplayName("Should reject invalid email format")
    void shouldRejectInvalidEmail() {
        RegisterRequest request = new RegisterRequest("invalid-email", "passwordpass", "tester", null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "email")).isTrue();
    }

    @Test
    @DisplayName("Should reject weak password")
    void shouldRejectWeakPassword() {
        RegisterRequest request = new RegisterRequest("test@example.com", "short", "tester", null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "password")).isTrue();
    }

    @Test
    @DisplayName("Should reject blank password")
    void shouldRejectBlankPassword() {
        RegisterRequest request = new RegisterRequest("test@example.com", "", "tester", null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "password")).isTrue();
    }

    @Test
    @DisplayName("Should reject blank fullName")
    void shouldRejectBlankName() {
        RegisterRequest request = new RegisterRequest("test@example.com", "passwordpass", "", null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "fullName")).isTrue();
    }

    @Test
    @DisplayName("Should reject fullName shorter than 3 characters")
    void shouldRejectFullNameTooShort() {
        RegisterRequest request = new RegisterRequest("test@example.com", "password123", "ab", null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "fullName")).isTrue();
    }

    @Test
    @DisplayName("Should reject fullName longer than 100 characters")
    void shouldRejectFullNameTooLong() {
        String fullName = "a".repeat(101);
        RegisterRequest request = new RegisterRequest("test@example.com", "password123", fullName, null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(hasViolationFor(violations, "fullName")).isTrue();
    }

    @Test
    @DisplayName("Should accept fullName at minimum length")
    void shouldAcceptFullNameAtMinimumLength() {
        RegisterRequest request = new RegisterRequest("test@example.com", "password123", "Joe", null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("Should accept fullName at maximum length")
    void shouldAcceptFullNameAtMaximumLength() {
        String fullName = "a".repeat(100);
        RegisterRequest request = new RegisterRequest("test@example.com", "password123", fullName, null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    @Test
    @DisplayName("Should accept valid registeration request")
    void shouldAcceptValidRegisterationRequest() {
        RegisterRequest request = new RegisterRequest("test@example.com", "Passwordpass123!", "tester", null);

        Set<ConstraintViolation<RegisterRequest>> violations = validator.validate(request);

        assertThat(violations).isEmpty();
    }

    private static boolean hasViolationFor(Set<ConstraintViolation<RegisterRequest>> violations, String field){
        return violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals(field));
    }
}
