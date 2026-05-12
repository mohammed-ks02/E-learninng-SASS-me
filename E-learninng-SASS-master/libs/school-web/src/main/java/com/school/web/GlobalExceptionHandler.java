package com.school.web;

import com.school.core.constants.HeaderNames;
import com.school.core.error.ApiError;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(DomainException.class)
  public ResponseEntity<ApiError> handleDomainException(
      DomainException ex,
      HttpServletRequest request
  ) {
    String correlationId = resolveCorrelationId(request);
    ApiError body = ApiError.from(ex, correlationId);
    return ResponseEntity.status(mapStatus(ex.getCode())).body(body);
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiError> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpServletRequest request
  ) {
    List<ValidationError> errors = ex.getBindingResult().getFieldErrors().stream()
        .map(GlobalExceptionHandler::toValidationError)
        .toList();
    ApiError body = ApiError.validation("Validation failed", errors, resolveCorrelationId(request));
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ApiError> handleConstraintViolation(
      ConstraintViolationException ex,
      HttpServletRequest request
  ) {
    List<ValidationError> errors = ex.getConstraintViolations().stream()
        .map(violation -> ValidationError.of(
            violation.getPropertyPath() == null ? null : violation.getPropertyPath().toString(),
            defaultMessage(violation.getMessage())
        ))
        .toList();
    ApiError body = ApiError.validation("Validation failed", errors, resolveCorrelationId(request));
    return ResponseEntity.badRequest().body(body);
  }

  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ApiError> handleAccessDenied(
      AccessDeniedException ex,
      HttpServletRequest request
  ) {
    ApiError body = ApiError.of(ErrorCode.FORBIDDEN, "Access denied", resolveCorrelationId(request));
    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
  }

  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ApiError> handleNoResourceFound(
      NoResourceFoundException ex,
      HttpServletRequest request
  ) {
    ApiError body = ApiError.of(ErrorCode.NOT_FOUND, "Resource not found", resolveCorrelationId(request));
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiError> handleUnhandledException(
      Exception ex,
      HttpServletRequest request
  ) {
    LOGGER.error("Unhandled exception", ex);
    ApiError body = ApiError.of(ErrorCode.INTERNAL_ERROR, "Internal server error", resolveCorrelationId(request));
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
  }

  static HttpStatus mapStatus(ErrorCode code) {
    return switch (code) {
      case VALIDATION_ERROR, BAD_REQUEST, TENANT_CONTEXT_REQUIRED -> HttpStatus.BAD_REQUEST;
      case NOT_FOUND -> HttpStatus.NOT_FOUND;
      case CONFLICT -> HttpStatus.CONFLICT;
      case FORBIDDEN, TENANT_MISMATCH -> HttpStatus.FORBIDDEN;
      case UNAUTHORIZED, TENANT_CLAIM_MISSING -> HttpStatus.UNAUTHORIZED;
      case RATE_LIMITED -> HttpStatus.TOO_MANY_REQUESTS;
      case SERVICE_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
      case INTERNAL_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
    };
  }

  private static String resolveCorrelationId(HttpServletRequest request) {
    String correlationId = normalize(MDC.get(RequestContext.MDC_CORRELATION_ID));
    if (correlationId != null) {
      return correlationId;
    }
    if (request == null) {
      return null;
    }
    return normalize(request.getHeader(HeaderNames.CORRELATION_ID));
  }

  private static ValidationError toValidationError(FieldError fieldError) {
    return ValidationError.of(fieldError.getField(), defaultMessage(fieldError.getDefaultMessage()));
  }

  private static String defaultMessage(String value) {
    return (value == null || value.isBlank()) ? "Invalid value" : value;
  }

  private static String normalize(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
