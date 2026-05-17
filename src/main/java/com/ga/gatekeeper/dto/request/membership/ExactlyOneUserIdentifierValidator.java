package com.ga.gatekeeper.dto.request.membership;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ExactlyOneUserIdentifierValidator
        implements ConstraintValidator<ExactlyOneUserIdentifier, CreateMembershipRequest> {

    private static final String REQUIRED_MESSAGE = "User ID or email is required";
    private static final String AMBIGUOUS_MESSAGE = "Provide either user_id or email, not both";

    @Override
    public boolean isValid(CreateMembershipRequest request, ConstraintValidatorContext context) {
        if (request == null) {
            return true;
        }

        boolean hasUserId = request.userId() != null;
        boolean hasEmail = request.email() != null && !request.email().isBlank();

        if (hasUserId == hasEmail) {
            context.disableDefaultConstraintViolation();
            String message = hasUserId ? AMBIGUOUS_MESSAGE : REQUIRED_MESSAGE;
            context.buildConstraintViolationWithTemplate(message)
                    .addPropertyNode("userId")
                    .addConstraintViolation();
            context.buildConstraintViolationWithTemplate(message)
                    .addPropertyNode("email")
                    .addConstraintViolation();
            return false;
        }

        return true;
    }
}
