package com.ga.gatekeeper.dto.request.admin;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ExactlyOneRoleIdentifierValidator.class)
public @interface ExactlyOneRoleIdentifier {

    String message() default "Exactly one of role_code or role_id is required";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
