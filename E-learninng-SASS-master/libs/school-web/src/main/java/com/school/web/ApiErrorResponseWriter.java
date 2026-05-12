package com.school.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.core.error.ApiError;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

public class ApiErrorResponseWriter {
  private final ObjectMapper objectMapper;

  public ApiErrorResponseWriter(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  public void write(
      HttpServletRequest request,
      HttpServletResponse response,
      HttpStatus status,
      DomainException exception
  ) throws IOException {
    write(
        request,
        response,
        status,
        exception.getCode(),
        exception.getMessage(),
        exception.getValidationErrors()
    );
  }

  public void write(
      HttpServletRequest request,
      HttpServletResponse response,
      HttpStatus status,
      ErrorCode code,
      String message
  ) throws IOException {
    write(request, response, status, code, message, List.of());
  }

  public void write(
      HttpServletRequest request,
      HttpServletResponse response,
      HttpStatus status,
      ErrorCode code,
      String message,
      List<ValidationError> validationErrors
  ) throws IOException {
    if (response.isCommitted()) {
      return;
    }

    ApiError body = new ApiError(
        code,
        message,
        validationErrors,
        RequestContext.resolveCorrelationId(request),
        null
    );

    response.setStatus(status.value());
    response.setCharacterEncoding("UTF-8");
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    objectMapper.writeValue(response.getOutputStream(), body);
  }
}
