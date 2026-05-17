package com.ga.gatekeeper.dto.request.membership;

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
@Constraint(validatedBy = ExactlyOneUserIdentifierValidator.class)
public @interface ExactlyOneUserIdentifier {

    String message() default "Exactly one of user_id or email is required";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
