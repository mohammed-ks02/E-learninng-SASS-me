package com.school.gateway.tenant;

public class TenantLookupException extends RuntimeException {
  public TenantLookupException(String message) {
    super(message);
  }
}
