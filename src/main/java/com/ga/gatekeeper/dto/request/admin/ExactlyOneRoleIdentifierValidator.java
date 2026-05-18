package com.ga.gatekeeper.dto.request.admin;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ExactlyOneRoleIdentifierValidator
        implements ConstraintValidator<ExactlyOneRoleIdentifier, AssignPlatformRoleRequest> {

    private static final String REQUIRED_MESSAGE = "Role code or role id is required";
    private static final String AMBIGUOUS_MESSAGE = "Provide either role_code or role_id, not both";

    @Override
    public boolean isValid(AssignPlatformRoleRequest request, ConstraintValidatorContext context) {
        if (request == null) {
            return true;
        }

        boolean hasRoleCode = request.roleCode() != null && !request.roleCode().isBlank();
        boolean hasRoleId = request.roleId() != null;

        if (hasRoleCode == hasRoleId) {
            context.disableDefaultConstraintViolation();
            String message = hasRoleCode ? AMBIGUOUS_MESSAGE : REQUIRED_MESSAGE;
            context.buildConstraintViolationWithTemplate(message)
                    .addPropertyNode("roleCode")
                    .addConstraintViolation();
            context.buildConstraintViolationWithTemplate(message)
                    .addPropertyNode("roleId")
                    .addConstraintViolation();
            return false;
        }

        return true;
    }
}
