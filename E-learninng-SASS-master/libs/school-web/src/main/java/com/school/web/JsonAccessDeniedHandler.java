package com.school.web;

import com.school.core.error.ErrorCode;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

public class JsonAccessDeniedHandler implements AccessDeniedHandler {
  private final ApiErrorResponseWriter errorResponseWriter;

  public JsonAccessDeniedHandler(ApiErrorResponseWriter errorResponseWriter) {
    this.errorResponseWriter = errorResponseWriter;
  }

  @Override
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessDeniedException accessDeniedException
  ) throws IOException, ServletException {
    errorResponseWriter.write(
        request,
        response,
        HttpStatus.FORBIDDEN,
        ErrorCode.FORBIDDEN,
        "Access denied"
    );
  }
}
