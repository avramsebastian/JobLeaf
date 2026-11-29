package com.seby.jobleaf.infrastructure.web.exception;

import com.seby.jobleaf.domain.exceptions.auth.InvalidCredentialsException;
import com.seby.jobleaf.domain.exceptions.auth.UserAlreadyExistsException;
import com.seby.jobleaf.domain.exceptions.company.CompanyAlreadyExistsException;
import com.seby.jobleaf.domain.exceptions.job.InvalidJobStatusChangeException;
import com.seby.jobleaf.domain.exceptions.jobapplication.JobApplicationConflictException;
import com.seby.jobleaf.domain.exceptions.payment.InvalidPaymentException;
import com.seby.jobleaf.domain.exceptions.payment.PaymentNotCompletedException;
import com.seby.jobleaf.domain.exceptions.payment.PaymentProviderException;
import com.seby.jobleaf.domain.exceptions.profile.ProfileIncompleteException;
import com.seby.jobleaf.domain.exceptions.user.PremiumConflictException;
import com.seby.jobleaf.domain.exceptions.user.EmployerAccessException;
import com.seby.jobleaf.domain.exceptions.user.JobSeekerAccessException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import com.seby.jobleaf.domain.exceptions.user.UserRoleConflictException;
import com.seby.jobleaf.domain.exceptions.domain.DomainValidationException;
import com.seby.jobleaf.domain.exceptions.domain.ResourceNotFoundException;
import com.seby.jobleaf.infrastructure.web.security.captcha.CaptchaVerificationException;
import com.seby.jobleaf.infrastructure.web.security.ratelimit.RateLimitExceededException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.util.DisconnectedClientHelper;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Translates exceptions into {@link ProblemDetail} responses ({@code application/problem+json}).
 * <p>
 * Spring MVC exceptions (unknown route, malformed body, unsupported method or media type, validation) keep their
 * own 4xx status through {@link ResponseEntityExceptionHandler}. Unexpected exceptions become a generic 500 whose
 * details are logged but never sent to the client.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    static final String PROBLEM_TYPE_BASE = "https://jobleaf.local/problems/";
    static final String ERRORS_PROPERTY = "errors";
    static final String RETRY_AFTER_PROPERTY = "retryAfterSeconds";
    static final String TRACE_ID_PROPERTY = "traceId";
    /**
     * Micrometer Tracing puts the current trace id into the logging MDC under this key; it is the id printed in every
     * log line ({@code [traceId-spanId]}) and the one Grafana Tempo searches by.
     */
    static final String TRACE_ID_MDC_KEY = "traceId";
    static final String GENERIC_ERROR_DETAIL = "An unexpected error occurred. Please try again later.";

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleResourceNotFound(ResourceNotFoundException exception,
                                                                WebRequest request) {
        log.debug("Resource not found: {}", exception.getMessage());
        return problem(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler(DomainValidationException.class)
    public ResponseEntity<ProblemDetail> handleDomainValidation(DomainValidationException exception,
                                                                WebRequest request) {
        log.debug("Domain validation failed: {}", exception.getMessage());
        ResponseEntity<ProblemDetail> response = problem(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
        response.getBody().setProperty(ERRORS_PROPERTY, Map.of(exception.getField(), exception.getMessage()));
        return response;
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ProblemDetail> handleInvalidCredentials(InvalidCredentialsException exception,
                                                                  WebRequest request) {
        return problem(HttpStatus.UNAUTHORIZED, exception.getMessage(), request);
    }

    /**
     * Reached through {@code ProblemDetailSecurityHandler} when a secured endpoint is called without credentials.
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> handleAuthentication(AuthenticationException exception, WebRequest request) {
        log.debug("Authentication failed for {}: {}", instancePath(request), exception.getMessage());
        String detail = switch (exception) {
            case CredentialsExpiredException _ -> "The access token has expired, please log in again";
            case BadCredentialsException _ -> "The access token is invalid";
            default -> "Authentication is required to access this resource";
        };
        return problem(HttpStatus.UNAUTHORIZED, detail, request);
    }

    /**
     * The stored user may not manage jobs right now: no longer an employer, or not assigned to a company.
     */
    /**
     * Only job seekers have a profile (checked against the stored user, the token can be outdated).
     */
    @ExceptionHandler(JobApplicationConflictException.class)
    public ResponseEntity<ProblemDetail> handleJobApplicationConflict(JobApplicationConflictException exception,
                                                                      WebRequest request) {
        log.debug("Job application conflict: {}", exception.getMessage());
        return problem(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    /**
     * 409 with {@code errors.profile}, so the frontend can send the job seeker to the profile page.
     */
    @ExceptionHandler(ProfileIncompleteException.class)
    public ResponseEntity<ProblemDetail> handleProfileIncomplete(ProfileIncompleteException exception,
                                                                 WebRequest request) {
        ResponseEntity<ProblemDetail> response = problem(HttpStatus.CONFLICT, exception.getMessage(), request);
        response.getBody().setProperty(ERRORS_PROPERTY, Map.of(exception.getField(), exception.getMessage()));
        return response;
    }

    @ExceptionHandler(JobSeekerAccessException.class)
    public ResponseEntity<ProblemDetail> handleJobSeekerAccess(JobSeekerAccessException exception,
                                                               WebRequest request) {
        log.debug("Job seeker access denied: {}", exception.getMessage());
        return problem(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    /**
     * Premium is a one-time purchase.
     */
    @ExceptionHandler(PremiumConflictException.class)
    public ResponseEntity<ProblemDetail> handlePremiumConflict(PremiumConflictException exception,
                                                               WebRequest request) {
        log.debug("Premium conflict: {}", exception.getMessage());
        return problem(HttpStatus.CONFLICT, "You already have Premium", request);
    }

    /**
     * 402 Payment Required: the Stripe checkout exists but was not paid.
     */
    @ExceptionHandler(PaymentNotCompletedException.class)
    public ResponseEntity<ProblemDetail> handlePaymentNotCompleted(PaymentNotCompletedException exception,
                                                                   WebRequest request) {
        log.info("Payment not completed: {}", exception.getMessage());
        return problem(HttpStatus.PAYMENT_REQUIRED, "The payment was not completed", request);
    }

    /**
     * Someone else's, unknown or wrong-amount checkout: never counts as a Premium purchase.
     */
    @ExceptionHandler(InvalidPaymentException.class)
    public ResponseEntity<ProblemDetail> handleInvalidPayment(InvalidPaymentException exception, WebRequest request) {
        log.warn("Invalid payment confirmation for {}: {}", instancePath(request), exception.getMessage());
        return problem(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    /**
     * Stripe down, network problem or missing key: our side, so the details stay in the log, not in the answer.
     */
    @ExceptionHandler(PaymentProviderException.class)
    public ResponseEntity<ProblemDetail> handlePaymentProvider(PaymentProviderException exception,
                                                               WebRequest request) {
        log.error("Payment provider failed for {}: {}", instancePath(request), exception.getMessage(),
                exception.getCause());
        return problem(HttpStatus.BAD_GATEWAY, "Payments are not available right now. Please try again later.",
                request);
    }

    /**
     * An upload over the multipart limits (spring.servlet.multipart.*), rejected by Spring before the controller.
     */
    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException exception,
                                                                          HttpHeaders headers, HttpStatusCode status,
                                                                          WebRequest request) {
        ProblemDetail body = exception.getBody();
        body.setDetail("Files can be at most 10 MB each");
        return handleExceptionInternal(exception, body, headers, status, request);
    }

    @ExceptionHandler(EmployerAccessException.class)
    public ResponseEntity<ProblemDetail> handleEmployerAccess(EmployerAccessException exception, WebRequest request) {
        log.debug("Employer access denied: {}", exception.getMessage());
        return problem(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(InvalidJobStatusChangeException.class)
    public ResponseEntity<ProblemDetail> handleInvalidJobStatusChange(InvalidJobStatusChangeException exception,
                                                                      WebRequest request) {
        log.debug("Invalid job status change: {}", exception.getMessage());
        return problem(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    /**
     * The user's role does not allow the change (an admin made employer, a non-employer given a company).
     */
    @ExceptionHandler(UserRoleConflictException.class)
    public ResponseEntity<ProblemDetail> handleUserRoleConflict(UserRoleConflictException exception,
                                                                WebRequest request) {
        log.debug("User role conflict: {}", exception.getMessage());
        return problem(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler(CompanyAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleCompanyAlreadyExists(CompanyAlreadyExistsException exception,
                                                                    WebRequest request) {
        ResponseEntity<ProblemDetail> response = problem(HttpStatus.CONFLICT, exception.getMessage(), request);
        response.getBody().setProperty(ERRORS_PROPERTY, Map.of(exception.getField(), exception.getMessage()));
        return response;
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleUserAlreadyExists(UserAlreadyExistsException exception,
                                                                 WebRequest request) {
        ResponseEntity<ProblemDetail> response = problem(HttpStatus.CONFLICT, exception.getMessage(), request);
        response.getBody().setProperty(ERRORS_PROPERTY, Map.of(exception.getField(), exception.getMessage()));
        return response;
    }

    /**
     * Also reached for a missing or wrong CSRF token: {@link CsrfException} is an {@link AccessDeniedException}.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException exception, WebRequest request) {
        log.debug("Access denied for {}: {}", instancePath(request), exception.getMessage());
        String detail = exception instanceof CsrfException
                ? "The CSRF token is missing or invalid. Get one from /csrf-token/public and send it in the X-XSRF-TOKEN header"
                : "You do not have permission to access this resource";
        return problem(HttpStatus.FORBIDDEN, detail, request);
    }

    /**
     * Invalid query or path parameters, e.g. {@code pageSize=1000} against {@code @Max(100)}. The generated API
     * interfaces are {@code @Validated}, so Spring validates the parameters through method validation, which throws
     * this exception instead of the MVC {@link HandlerMethodValidationException}.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException exception,
                                                                   WebRequest request) {
        log.debug("Parameter validation failed for {}: {}", instancePath(request), exception.getMessage());
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> violation : exception.getConstraintViolations()) {
            errors.merge(parameterName(violation), violation.getMessage(), (a, b) -> a + ", " + b);
        }
        ResponseEntity<ProblemDetail> response = problem(HttpStatus.BAD_REQUEST, "Request validation failed", request);
        response.getBody().setProperty(ERRORS_PROPERTY, errors);
        return response;
    }

    /**
     * @return the last part of the property path, e.g. "pageSize" for "fetchNewContactMsgs.pageSize"
     */
    private static String parameterName(ConstraintViolation<?> violation) {
        String name = null;
        for (Path.Node node : violation.getPropertyPath()) {
            name = node.getName();
        }
        return name == null ? "request" : name;
    }

    /**
     * A client used up its requests ({@code RateLimitFilter}). {@code Retry-After} is the standard header for "when
     * may I try again"; {@code retryAfterSeconds} in the body is the same number, easy for the frontend to read.
     */
    /**
     * No "errors" map on purpose: the register page would try to show it under a form field that does not exist.
     */
    @ExceptionHandler(CaptchaVerificationException.class)
    public ResponseEntity<ProblemDetail> handleCaptchaVerification(CaptchaVerificationException exception,
                                                                   WebRequest request) {
        log.debug("Captcha check failed for {}", instancePath(request));
        return problem(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ProblemDetail> handleRateLimitExceeded(RateLimitExceededException exception,
                                                                 WebRequest request) {
        ResponseEntity<ProblemDetail> response = problem(HttpStatus.TOO_MANY_REQUESTS, exception.getMessage(), request);
        response.getBody().setProperty(RETRY_AFTER_PROPERTY, exception.getRetryAfterSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(exception.getRetryAfterSeconds()))
                .body(response.getBody());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception exception, WebRequest request) {
        if (DisconnectedClientHelper.isClientDisconnectedException(exception)) {
            return clientDisconnected(exception, request);
        }
        log.error("Unhandled exception for {}", instancePath(request), exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, GENERIC_ERROR_DETAIL, request);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
                                                                  HttpHeaders headers, HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            errors.merge(error.getField(), String.valueOf(error.getDefaultMessage()), (a, b) -> a + ", " + b);
        }
        ProblemDetail body = exception.getBody();
        body.setDetail("Request validation failed");
        body.setProperty(ERRORS_PROPERTY, errors);
        return handleExceptionInternal(exception, body, headers, status, request);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException exception,
                                                                            HttpHeaders headers, HttpStatusCode status,
                                                                            WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getParameterValidationResults().forEach(result -> errors.put(
                result.getMethodParameter().getParameterName(),
                result.getResolvableErrors().stream()
                        .map(MessageSourceResolvable::getDefaultMessage)
                        .collect(Collectors.joining(", "))));
        ProblemDetail body = exception.getBody();
        body.setDetail("Request validation failed");
        body.setProperty(ERRORS_PROPERTY, errors);
        return handleExceptionInternal(exception, body, headers, status, request);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body, HttpHeaders headers,
                                                             HttpStatusCode statusCode, WebRequest request) {
        if (DisconnectedClientHelper.isClientDisconnectedException(exception)) {
            return clientDisconnected(exception, request);
        }
        if (statusCode.is5xxServerError()) {
            log.error("Request to {} failed with status {}", instancePath(request), statusCode.value(), exception);
        } else {
            log.debug("Request to {} rejected with status {}: {}", instancePath(request), statusCode.value(),
                    exception.getMessage());
        }
        return super.handleExceptionInternal(exception, body, headers, statusCode, request);
    }

    /**
     * The browser closed the connection while we were still sending the answer (page reload, navigation, closed tab).
     * Nothing failed on our side and there is nobody left to answer, so no error log and no error response:
     * {@code null} tells Spring the exception is handled and nothing has to be written.
     */
    private <T> ResponseEntity<T> clientDisconnected(Exception exception, WebRequest request) {
        log.debug("Client disconnected before the response to {} was sent: {}", instancePath(request),
                exception.getMessage());
        return null;
    }

    /**
     * Fills in {@code type} and {@code instance} for the problems built by Spring MVC. Done here because Spring
     * only creates the {@link ProblemDetail} body after {@link #handleExceptionInternal} was called.
     */
    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers, HttpStatusCode statusCode,
                                                          WebRequest request) {
        if (body instanceof ProblemDetail problemDetail) {
            enrich(problemDetail, statusCode, request);
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail, WebRequest request) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
        enrich(problemDetail, status, request);
        return ResponseEntity.status(status).body(problemDetail);
    }

    private void enrich(ProblemDetail problemDetail, HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        String slug = status != null ? status.name().toLowerCase().replace('_', '-') : String.valueOf(statusCode.value());
        problemDetail.setType(URI.create(PROBLEM_TYPE_BASE + slug));
        if (problemDetail.getTitle() == null && status != null) {
            problemDetail.setTitle(status.getReasonPhrase());
        }
        problemDetail.setInstance(URI.create(instancePath(request)));
        // The trace id lets a user report an error ("traceId 63f8...") and us find exactly that request in the logs
        String traceId = MDC.get(TRACE_ID_MDC_KEY);
        if (traceId != null && !traceId.isBlank()) {
            problemDetail.setProperty(TRACE_ID_PROPERTY, traceId);
        }
    }

    private static String instancePath(WebRequest request) {
        if (request instanceof ServletWebRequest servletWebRequest) {
            return servletWebRequest.getRequest().getRequestURI();
        }
        return request.getDescription(false).replaceFirst("^uri=", "");
    }
}
