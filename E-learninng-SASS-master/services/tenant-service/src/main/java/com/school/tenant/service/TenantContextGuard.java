package com.school.tenant.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.web.TenantContextHolder;
import org.springframework.stereotype.Component;

@Component
public class TenantContextGuard {

  public String currentTenantId() {
    return TenantContextHolder.getOrThrow();
  }

  public void requireTenant(String tenantId) {
    if (!currentTenantId().equals(tenantId)) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Cross-tenant access denied");
    }
  }
}
