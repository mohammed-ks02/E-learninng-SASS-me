package com.school.tenant.repository;

import com.school.tenant.domain.TenantSettings;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantSettingsRepository extends JpaRepository<TenantSettings, String> {
  List<TenantSettings> findAllByTenantIdOrderBySettingKeyAsc(String tenantId);

  Page<TenantSettings> findAllByTenantId(String tenantId, Pageable pageable);

  Optional<TenantSettings> findByTenantIdAndSettingKey(String tenantId, String settingKey);
}
