package com.ga.gatekeeper.exception;

import com.ga.gatekeeper.dto.response.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final String INVALID_EMAIL_OR_PASSWORD_MESSAGE = "Email or password are invalid";
    private static final String EMAIL_NOT_VERIFIED_MESSAGE = "Email must be verified before login";
    private static final String INVALID_TOKEN_MESSAGE = "Invalid or expired token";
    private static final String INCORRECT_PASSWORD_MESSAGE = "Current password is incorrect";
    private static final String SAME_PASSWORD_MESSAGE = "New password must be different from current password";
    private static final String ORGANIZATION_NOT_FOUND_MESSAGE = "Organization not found";
    private static final String MEMBERSHIP_NOT_FOUND_MESSAGE = "Membership not found";
    private static final String ORGANIZATION_ACCESS_DENIED_MESSAGE = "You do not have access to this organization";
    private static final String API_SERVICE_NOT_FOUND_MESSAGE = "API service not found";
    private static final String ROUTE_RULE_NOT_FOUND_MESSAGE = "Route rule not found";
    private static final String API_KEY_NOT_FOUND_MESSAGE = "API key not found";
    private static final String API_CONSUMER_NOT_FOUND_MESSAGE = "API consumer not found";
    private static final String RATE_LIMIT_POLICY_NOT_FOUND_MESSAGE = "Rate limit policy not found";
    private static final String USAGE_LOG_NOT_FOUND_MESSAGE = "Usage log not found";
    private static final String USER_NOT_FOUND_MESSAGE = "User not found";
    private static final String SELF_SUSPENSION_FORBIDDEN_MESSAGE = "You cannot suspend or delete your own account";
    private static final String SELF_REACTIVATION_FORBIDDEN_MESSAGE = "Self-reactivation requires admin assistance";
    private static final String DUPLICATE_MEMBERSHIP_MESSAGE = "User is already a member of this organization";
    private static final String LAST_ORGANIZATION_OWNER_MESSAGE = "Cannot remove or demote the last organization owner";
    private static final String LAST_PLATFORM_ADMIN_MESSAGE = "Cannot remove the last platform administrator";
    private static final String PLATFORM_ROLE_ASSIGNMENT_NOT_FOUND_MESSAGE = "Platform role assignment not found";
    private static final String SELF_MEMBERSHIP_REMOVAL_FORBIDDEN_MESSAGE = "You cannot remove your own membership";
    private static final String INVITE_EMAIL_MISMATCH_MESSAGE = "Email does not match the invite";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "Validation failed",
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InviteEmailMismatchException.class)
    public ResponseEntity<ErrorResponse> handleInviteEmailMismatch(
            InviteEmailMismatchException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("email", INVITE_EMAIL_MISMATCH_MESSAGE);

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                INVITE_EMAIL_MISMATCH_MESSAGE,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateEmail(
            DuplicateEmailException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("email", INVALID_EMAIL_OR_PASSWORD_MESSAGE);
        fieldErrors.put("password", INVALID_EMAIL_OR_PASSWORD_MESSAGE);

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                INVALID_EMAIL_OR_PASSWORD_MESSAGE,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler({BadCredentialsException.class, DisabledException.class})
    public ResponseEntity<ErrorResponse> handleAuthenticationFailure(
            Exception ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("email", INVALID_EMAIL_OR_PASSWORD_MESSAGE);
        fieldErrors.put("password", INVALID_EMAIL_OR_PASSWORD_MESSAGE);

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                INVALID_EMAIL_OR_PASSWORD_MESSAGE,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(body);
    }

    @ExceptionHandler(EmailNotVerifiedException.class)
    public ResponseEntity<ErrorResponse> handleEmailNotVerified(
            EmailNotVerifiedException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("email", EMAIL_NOT_VERIFIED_MESSAGE);

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                EMAIL_NOT_VERIFIED_MESSAGE,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }

    @ExceptionHandler(IncorrectPasswordException.class)
    public ResponseEntity<ErrorResponse> handleIncorrectPassword(
            IncorrectPasswordException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("current_password", INCORRECT_PASSWORD_MESSAGE);

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                INCORRECT_PASSWORD_MESSAGE,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(SamePasswordException.class)
    public ResponseEntity<ErrorResponse> handleSamePassword(
            SamePasswordException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("new_password", SAME_PASSWORD_MESSAGE);

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                SAME_PASSWORD_MESSAGE,
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler({
            InvalidTokenException.class,
            ExpiredTokenException.class,
            AlreadyUsedTokenException.class
    })
    public ResponseEntity<ErrorResponse> handleInvalidToken(
            Exception ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                INVALID_TOKEN_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(OrganizationNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleOrganizationNotFound(
            OrganizationNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ORGANIZATION_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUserNotFound(
            UserNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                USER_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(SelfSuspensionForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleSelfSuspensionForbidden(
            SelfSuspensionForbiddenException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                SELF_SUSPENSION_FORBIDDEN_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(SelfReactivationForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleSelfReactivationForbidden(
            SelfReactivationForbiddenException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                SELF_REACTIVATION_FORBIDDEN_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(DuplicateMembershipException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateMembership(
            DuplicateMembershipException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                DUPLICATE_MEMBERSHIP_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler(LastOrganizationOwnerException.class)
    public ResponseEntity<ErrorResponse> handleLastOrganizationOwner(
            LastOrganizationOwnerException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                LAST_ORGANIZATION_OWNER_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(SelfMembershipRemovalForbiddenException.class)
    public ResponseEntity<ErrorResponse> handleSelfMembershipRemovalForbidden(
            SelfMembershipRemovalForbiddenException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                SELF_MEMBERSHIP_REMOVAL_FORBIDDEN_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InvalidOrganizationRoleException.class)
    public ResponseEntity<ErrorResponse> handleInvalidOrganizationRole(
            InvalidOrganizationRoleException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("role_code", ex.getMessage());

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InvalidPlatformRoleException.class)
    public ResponseEntity<ErrorResponse> handleInvalidPlatformRole(
            InvalidPlatformRoleException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("role_code", ex.getMessage());

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(LastPlatformAdminException.class)
    public ResponseEntity<ErrorResponse> handleLastPlatformAdmin(
            LastPlatformAdminException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                LAST_PLATFORM_ADMIN_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(PlatformRoleAssignmentNotFoundException.class)
    public ResponseEntity<ErrorResponse> handlePlatformRoleAssignmentNotFound(
            PlatformRoleAssignmentNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                PLATFORM_ROLE_ASSIGNMENT_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(MembershipNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleMembershipNotFound(
            MembershipNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                MEMBERSHIP_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(OrganizationAccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleOrganizationAccessDenied(
            OrganizationAccessDeniedException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                ORGANIZATION_ACCESS_DENIED_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }

    @ExceptionHandler(DuplicateOrganizationSlugException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateOrganizationSlug(
            DuplicateOrganizationSlugException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("slug", ex.getMessage());

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(ApiServiceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleApiServiceNotFound(
            ApiServiceNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                API_SERVICE_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(RouteRuleNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleRouteRuleNotFound(
            RouteRuleNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                ROUTE_RULE_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(DuplicateApiServiceSlugException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateApiServiceSlug(
            DuplicateApiServiceSlugException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("slug", ex.getMessage());

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(DuplicateRouteRuleException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateRouteRule(
            DuplicateRouteRuleException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("route_rule", ex.getMessage());

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InvalidServiceStatusTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidServiceStatusTransition(
            InvalidServiceStatusTransitionException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InvalidRouteRuleException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRouteRule(
            InvalidRouteRuleException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InvalidAnalyticsQueryException.class)
    public ResponseEntity<ErrorResponse> handleInvalidAnalyticsQuery(
            InvalidAnalyticsQueryException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(ApiKeyNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleApiKeyNotFound(
            ApiKeyNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                API_KEY_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(UsageLogNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUsageLogNotFound(
            UsageLogNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                USAGE_LOG_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(InvalidApiKeyException.class)
    public ResponseEntity<ErrorResponse> handleInvalidApiKey(
            InvalidApiKeyException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InvalidApiKeyStatusTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidApiKeyStatusTransition(
            InvalidApiKeyStatusTransitionException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(ApiConsumerNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleApiConsumerNotFound(
            ApiConsumerNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                API_CONSUMER_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(InvalidConsumerStatusTransitionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidConsumerStatusTransition(
            InvalidConsumerStatusTransitionException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(ApiRateLimitPolicyNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleApiRateLimitPolicyNotFound(
            ApiRateLimitPolicyNotFoundException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                RATE_LIMIT_POLICY_NOT_FOUND_MESSAGE,
                request.getRequestURI()
        );
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(DuplicateApiRateLimitPolicyException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateApiRateLimitPolicy(
            DuplicateApiRateLimitPolicyException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("rate_limit_policy", ex.getMessage());

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler(InvalidApiRateLimitPolicyException.class)
    public ResponseEntity<ErrorResponse> handleInvalidApiRateLimitPolicy(
            InvalidApiRateLimitPolicyException ex,
            HttpServletRequest request
    ) {
        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI()
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InvalidAvatarException.class)
    public ResponseEntity<ErrorResponse> handleInvalidAvatar(
            InvalidAvatarException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("file", ex.getMessage());

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(InvalidPostmanCollectionException.class)
    public ResponseEntity<ErrorResponse> handleInvalidPostmanCollection(
            InvalidPostmanCollectionException ex,
            HttpServletRequest request
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put("file", ex.getMessage());

        ErrorResponse body = ErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                ex.getMessage(),
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.badRequest().body(body);
    }
}
