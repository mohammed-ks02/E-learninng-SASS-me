package com.school.web;

@Deprecated(forRemoval = false)
public class InternalApiSecretFilter extends InternalApiSecurityFilter {
  public InternalApiSecretFilter(ApiErrorResponseWriter errorResponseWriter, String ignoredSecret) {
    super(errorResponseWriter);
  }
}
