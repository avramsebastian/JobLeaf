package com.seby.jobleaf.infrastructure.web.exception;

import com.seby.jobleaf.domain.exceptions.auth.InvalidCredentialsException;
import com.seby.jobleaf.domain.exceptions.company.CompanyNotFoundException;
import com.seby.jobleaf.domain.exceptions.domain.DomainValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.slf4j.MDC;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private ServletWebRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        request = new ServletWebRequest(new MockHttpServletRequest("POST", "/jobleaf/contacts"));
    }

    @SuppressWarnings("unused")
    private void createContact(Object body) {
        // target method for the MethodParameter of MethodArgumentNotValidException
    }

    private static ProblemDetail problemOf(ResponseEntity<?> response) {
        assertThat(response.getBody()).isInstanceOf(ProblemDetail.class);
        return (ProblemDetail) response.getBody();
    }

    @Test
    @DisplayName("Should map a missing resource to 404 with a typed problem")
    void handleResourceNotFound_returns404() {
        // Given
        CompanyNotFoundException exception = new CompanyNotFoundException("Company with id 42 not found");

        // When
        ResponseEntity<ProblemDetail> response = handler.handleResourceNotFound(exception, request);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        ProblemDetail problem = problemOf(response);
        assertThat(problem.getStatus()).isEqualTo(404);
        assertThat(problem.getTitle()).isEqualTo("Not Found");
        assertThat(problem.getDetail()).isEqualTo("Company with id 42 not found");
        assertThat(problem.getType()).isEqualTo(URI.create("https://jobleaf.local/problems/not-found"));
        assertThat(problem.getInstance()).isEqualTo(URI.create("/jobleaf/contacts"));
    }

    @Test
    @DisplayName("Should map a domain validation error to 400 with the failing field")
    void handleDomainValidation_returns400WithField() {
        // Given
        DomainValidationException exception = DomainValidationException.requiredField("name", "Contact");

        // When
        ResponseEntity<ProblemDetail> response = handler.handleDomainValidation(exception, request);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ProblemDetail problem = problemOf(response);
        assertThat(problem.getDetail()).isEqualTo("Contact name is required");
        assertThat(problem.getType()).isEqualTo(URI.create("https://jobleaf.local/problems/bad-request"));
        assertThat(problem.getProperties()).containsEntry("errors", Map.of("name", "Contact name is required"));
    }

    @Test
    @DisplayName("Should map a missing authentication to 401 with a typed problem")
    void handleAuthentication_returns401() {
        // Given
        InsufficientAuthenticationException exception =
                new InsufficientAuthenticationException("Full authentication is required");

        // When
        ResponseEntity<ProblemDetail> response = handler.handleAuthentication(exception, request);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        ProblemDetail problem = problemOf(response);
        assertThat(problem.getDetail()).isEqualTo("Authentication is required to access this resource");
        assertThat(problem.getType()).isEqualTo(URI.create("https://jobleaf.local/problems/unauthorized"));
        assertThat(problem.getInstance()).isEqualTo(URI.create("/jobleaf/contacts"));
    }

    @Test
    @DisplayName("Should map wrong login credentials to 401 with the generic message")
    void handleInvalidCredentials_returns401() {
        ResponseEntity<ProblemDetail> response = handler.handleInvalidCredentials(new InvalidCredentialsException(), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(problemOf(response).getDetail()).isEqualTo("Invalid email or password");
    }

    @Test
    @DisplayName("Should tell the client when the access token expired or is invalid")
    void handleAuthentication_explainsTokenProblems() {
        assertThat(problemOf(handler.handleAuthentication(new CredentialsExpiredException("JWT expired"), request))
                .getDetail()).isEqualTo("The access token has expired, please log in again");
        assertThat(problemOf(handler.handleAuthentication(new BadCredentialsException("Invalid JWT"), request))
                .getDetail()).isEqualTo("The access token is invalid");
    }

    @Test
    @DisplayName("Should map an access denial to 403 with a typed problem")
    void handleAccessDenied_returns403() {
        // When
        ResponseEntity<ProblemDetail> response = handler.handleAccessDenied(new AccessDeniedException("Access Denied"), request);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        ProblemDetail problem = problemOf(response);
        assertThat(problem.getDetail()).isEqualTo("You do not have permission to access this resource");
        assertThat(problem.getType()).isEqualTo(URI.create("https://jobleaf.local/problems/forbidden"));
    }

    @Test
    @DisplayName("Should treat a browser that closed the connection as handled: no 500, nothing to write")
    void clientDisconnected_isNotAnError() {
        // What Tomcat throws when the browser goes away mid-response (reload, navigation, closed tab)
        var abort = new org.apache.catalina.connector.ClientAbortException(
                new java.io.IOException("An established connection was aborted by the software in your host machine"));
        var writeFailure = new org.springframework.http.converter.HttpMessageNotWritableException(
                "Could not write JSON", abort);

        assertThat(handler.handleUnexpected(writeFailure, request)).isNull();
    }

    @Test
    @DisplayName("Should map unexpected exceptions to a generic 500 without leaking the exception message")
    void handleUnexpected_returnsGeneric500() {
        // Given
        IllegalStateException exception = new IllegalStateException("could not execute statement: ERROR: relation \"contacts\"");

        // When
        ResponseEntity<ProblemDetail> response = handler.handleUnexpected(exception, request);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        ProblemDetail problem = problemOf(response);
        assertThat(problem.getDetail()).isEqualTo(GlobalExceptionHandler.GENERIC_ERROR_DETAIL);
        assertThat(problem.getDetail()).doesNotContain("relation");
        assertThat(problem.getType()).isEqualTo(URI.create("https://jobleaf.local/problems/internal-server-error"));
    }

    @Test
    @DisplayName("Should return 400 with one message per invalid field for body validation errors")
    void handleMethodArgumentNotValid_returnsFieldErrors() throws NoSuchMethodException {
        // Given
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "createContactRequest");
        bindingResult.addError(new FieldError("createContactRequest", "email", "must be a well-formed email address"));
        bindingResult.addError(new FieldError("createContactRequest", "message", "size must be between 10 and 255"));
        bindingResult.addError(new FieldError("createContactRequest", "message", "must not be blank"));
        MethodParameter parameter = new MethodParameter(
                GlobalExceptionHandlerTest.class.getDeclaredMethod("createContact", Object.class), 0);
        MethodArgumentNotValidException exception = new MethodArgumentNotValidException(parameter, bindingResult);

        // When
        ResponseEntity<Object> response = handler.handleMethodArgumentNotValid(
                exception, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        ProblemDetail problem = problemOf(response);
        assertThat(problem.getDetail()).isEqualTo("Request validation failed");
        assertThat(problem.getType()).isEqualTo(URI.create("https://jobleaf.local/problems/bad-request"));
        assertThat(problem.getProperties()).containsEntry("errors", Map.of(
                "email", "must be a well-formed email address",
                "message", "size must be between 10 and 255, must not be blank"
        ));
    }

    @Test
    @DisplayName("Should return 400 with the joined messages per parameter for method validation errors")
    void handleHandlerMethodValidation_returnsJoinedMessagesPerParameter() {
        // Given
        MethodParameter parameter = mock(MethodParameter.class);
        when(parameter.getParameterName()).thenReturn("companyId");
        MessageSourceResolvable tooShort = mock(MessageSourceResolvable.class);
        when(tooShort.getDefaultMessage()).thenReturn("size must be between 36 and 36");
        MessageSourceResolvable badPattern = mock(MessageSourceResolvable.class);
        when(badPattern.getDefaultMessage()).thenReturn("must match the UUID pattern");
        ParameterValidationResult result = mock(ParameterValidationResult.class);
        when(result.getMethodParameter()).thenReturn(parameter);
        when(result.getResolvableErrors()).thenReturn(List.of(tooShort, badPattern));
        HandlerMethodValidationException exception = mock(HandlerMethodValidationException.class);
        when(exception.getParameterValidationResults()).thenReturn(List.of(result));
        when(exception.getBody()).thenReturn(ProblemDetail.forStatus(HttpStatus.BAD_REQUEST));

        // When
        ResponseEntity<Object> response = handler.handleHandlerMethodValidationException(
                exception, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(problemOf(response).getProperties())
                .containsEntry("errors", Map.of("companyId", "size must be between 36 and 36, must match the UUID pattern"));
    }

    @Test
    @DisplayName("Should keep Spring's 404 for unknown routes and add type and instance")
    void unknownRoute_returns404Problem() throws Exception {
        // Given
        NoResourceFoundException exception = new NoResourceFoundException(HttpMethod.GET, "/jobleaf/does-not-exist", "jobleaf/does-not-exist");

        // When
        ResponseEntity<Object> response = handler.handleException(exception, request);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        ProblemDetail problem = problemOf(response);
        assertThat(problem.getType()).isEqualTo(URI.create("https://jobleaf.local/problems/not-found"));
        assertThat(problem.getInstance()).isEqualTo(URI.create("/jobleaf/contacts"));
    }

    @Test
    @DisplayName("Should keep Spring's 405 for unsupported methods")
    void unsupportedMethod_returns405Problem() throws Exception {
        // Given
        HttpRequestMethodNotSupportedException exception = new HttpRequestMethodNotSupportedException("DELETE", List.of("GET"));

        // When
        ResponseEntity<Object> response = handler.handleException(exception, request);

        // Then
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(problemOf(response).getType()).isEqualTo(URI.create("https://jobleaf.local/problems/method-not-allowed"));
    }

    @Test
    @DisplayName("Should add the current trace id to the problem, so a reported error can be found in the logs")
    void problem_containsTraceId() {
        MDC.put("traceId", "63f8e5ed75b323c150773cd9b6a40438");
        try {
            ResponseEntity<ProblemDetail> response = handler.handleResourceNotFound(
                    new CompanyNotFoundException("Company with id 42 not found"), request);
            ResponseEntity<ProblemDetail> serverError = handler.handleUnexpected(new IllegalStateException("boom"),
                    request);

            assertThat(problemOf(response).getProperties()).containsEntry("traceId", "63f8e5ed75b323c150773cd9b6a40438");
            assertThat(problemOf(serverError).getProperties()).containsEntry("traceId", "63f8e5ed75b323c150773cd9b6a40438");
        } finally {
            MDC.remove("traceId");
        }
    }

    @Test
    @DisplayName("Should leave the trace id out when there is no trace")
    void problem_withoutTrace() {
        ResponseEntity<ProblemDetail> response = handler.handleResourceNotFound(
                new CompanyNotFoundException("Company with id 42 not found"), request);

        // getProperties() is null when no extra property was set at all
        Map<String, Object> properties = problemOf(response).getProperties();
        assertThat(properties == null ? Map.of() : properties).doesNotContainKey("traceId");
    }
}
