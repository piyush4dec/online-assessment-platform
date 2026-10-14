package com.chalknboard.shared.infra;

import com.chalknboard.shared.application.ApiError;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps domain and framework exceptions onto the error catalogue (LLD §17). */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final Map<String, HttpStatus> STATUS_BY_CODE = Map.ofEntries(
            Map.entry("INVALID_CREDENTIALS", HttpStatus.UNAUTHORIZED),
            Map.entry("UNAUTHENTICATED", HttpStatus.UNAUTHORIZED),
            Map.entry("INVALID_TOKEN", HttpStatus.UNAUTHORIZED),
            Map.entry("TOKEN_EXPIRED", HttpStatus.UNAUTHORIZED),
            Map.entry("TOKEN_REVOKED", HttpStatus.UNAUTHORIZED),
            Map.entry("INVALID_INVITE_TOKEN", HttpStatus.UNAUTHORIZED),
            Map.entry("EMAIL_MISMATCH", HttpStatus.UNAUTHORIZED),
            Map.entry("REFRESH_TOKEN_INVALID", HttpStatus.UNAUTHORIZED),
            Map.entry("INSUFFICIENT_ROLE", HttpStatus.FORBIDDEN),
            Map.entry("CROSS_TENANT_ACCESS", HttpStatus.FORBIDDEN),
            Map.entry("TENANT_NOT_FOUND", HttpStatus.NOT_FOUND),
            Map.entry("RESOURCE_NOT_FOUND", HttpStatus.NOT_FOUND),
            Map.entry("DUPLICATE_CANDIDATE_EMAIL", HttpStatus.CONFLICT),
            Map.entry("SESSION_ALREADY_STARTED", HttpStatus.CONFLICT),
            Map.entry("SUBDOMAIN_TAKEN", HttpStatus.CONFLICT),
            Map.entry("RATE_LIMIT_EXCEEDED", HttpStatus.TOO_MANY_REQUESTS));

    @ExceptionHandler(BusinessRuleException.class)
    public ResponseEntity<ApiError> handleBusinessRule(BusinessRuleException ex) {
        log.debug("Request rejected code={}", ex.code());
        return respond(statusFor(ex.code()), ex.code(), Objects.toString(ex.getMessage(), ""));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(ResourceNotFoundException ex) {
        return respond(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", Objects.toString(ex.getMessage(), ""));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + " " + e.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.debug("Request validation failed detail={}", detail);
        return respond(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", detail);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex) {
        return respond(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Malformed request body");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
        return respond(HttpStatus.FORBIDDEN, "INSUFFICIENT_ROLE", Objects.toString(ex.getMessage(), ""));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Unexpected error");
    }

    /** Every other business rule violation is a 422 (LLD §17). */
    static HttpStatusCode statusFor(String code) {
        return STATUS_BY_CODE.getOrDefault(code, HttpStatus.UNPROCESSABLE_CONTENT);
    }

    private ResponseEntity<ApiError> respond(HttpStatusCode status, String code, String message) {
        String traceId = MDC.get("traceId");
        return ResponseEntity.status(status).body(ApiError.of(code, message, traceId));
    }
}
