package com.school.tenant.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.tenant.api.CreateTenantRequest;
import com.school.tenant.api.TenantSettingResponse;
import com.school.tenant.api.TenantResponse;
import com.school.tenant.api.TenantSettingEntryRequest;
import com.school.tenant.api.TenantSettingsResponse;
import com.school.tenant.api.UpdateTenantStatusRequest;
import com.school.tenant.api.UpsertTenantSettingsRequest;
import com.school.tenant.domain.Tenant;
import com.school.tenant.domain.TenantSettings;
import com.school.tenant.repository.TenantRepository;
import com.school.tenant.repository.TenantSettingsRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantAdministrationService {
  private static final Set<String> PATCHABLE_STATUSES = Set.of("ACTIVE", "SUSPENDED", "ARCHIVED");

  private final TenantRepository tenantRepository;
  private final TenantSettingsRepository tenantSettingsRepository;
  private final OutboxService outboxService;

  public TenantAdministrationService(
      TenantRepository tenantRepository,
      TenantSettingsRepository tenantSettingsRepository,
      OutboxService outboxService
  ) {
    this.tenantRepository = tenantRepository;
    this.tenantSettingsRepository = tenantSettingsRepository;
    this.outboxService = outboxService;
  }

  @Transactional
  public TenantResponse createTenant(CreateTenantRequest request) {
    String slug = normalizeSlug(request.slug());
    tenantRepository.findBySlug(slug).ifPresent(existing -> {
      throw new DomainException(ErrorCode.CONFLICT, "Tenant slug already exists");
    });

    Tenant tenant = Tenant.create(request.name(), slug, request.plan(), request.contactEmail());
    Tenant saved = tenantRepository.save(tenant);
    outboxService.append(saved.getId(), "Tenant", saved.getId(), "TENANT_CREATED", null, tenantSnapshot(saved));
    return TenantResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public TenantResponse getTenant(String tenantId) {
    return TenantResponse.from(requireTenant(tenantId));
  }

  @Transactional
  public TenantResponse updateStatus(String tenantId, UpdateTenantStatusRequest request) {
    Tenant tenant = requireTenant(tenantId);
    String newStatus = normalizeStatus(request.status());
    Map<String, Object> before = tenantSnapshot(tenant);

    if (!tenant.getStatus().equals(newStatus)) {
      tenant.updateStatus(newStatus);
    }

    Tenant saved = tenantRepository.save(tenant);
    if (!before.get("status").equals(saved.getStatus())) {
      outboxService.append(
          saved.getId(),
          "Tenant",
          saved.getId(),
          "TENANT_STATUS_CHANGED",
          before,
          tenantSnapshot(saved)
      );
    }

    return TenantResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResult<TenantSettingResponse> listSettings(String tenantId, int page, int size) {
    requireTenant(tenantId);
    return PageResult.from(
        tenantSettingsRepository.findAllByTenantId(
            tenantId,
            pageRequest(page, size, Sort.by(Sort.Direction.ASC, "settingKey").and(Sort.by(Sort.Direction.ASC, "id")))
        ),
        TenantSettingResponse::from
    );
  }

  @Transactional(readOnly = true)
  public Optional<String> findSettingValue(String tenantId, String key) {
    requireTenant(tenantId);
    String normalizedKey = normalizeSettingKey(key);
    return tenantSettingsRepository.findByTenantIdAndSettingKey(tenantId, normalizedKey)
        .map(TenantSettings::getValue);
  }

  @Transactional
  public TenantSettingsResponse upsertSettings(String tenantId, UpsertTenantSettingsRequest request) {
    requireTenant(tenantId);
    List<TenantSettings> beforeSettings = tenantSettingsRepository.findAllByTenantIdOrderBySettingKeyAsc(tenantId);
    validateUniqueKeys(request.settings());

    List<TenantSettings> toCreate = new ArrayList<>();
    for (TenantSettingEntryRequest setting : request.settings()) {
      String key = normalizeSettingKey(setting.key());
      tenantSettingsRepository.findByTenantIdAndSettingKey(tenantId, key)
          .ifPresentOrElse(
              existing -> existing.updateValue(setting.value()),
              () -> toCreate.add(TenantSettings.create(tenantId, key, setting.value()))
          );
    }
    if (!toCreate.isEmpty()) {
      tenantSettingsRepository.saveAll(toCreate);
    }

    List<TenantSettings> afterSettings = tenantSettingsRepository.findAllByTenantIdOrderBySettingKeyAsc(tenantId);
    outboxService.append(
        tenantId,
        "TenantSettings",
        tenantId,
        "TENANT_SETTINGS_UPDATED",
        settingsSnapshot(beforeSettings),
        settingsSnapshot(afterSettings)
    );

    return TenantSettingsResponse.from(tenantId, afterSettings);
  }

  @Transactional(readOnly = true)
  public Tenant requireTenant(String tenantId) {
    return tenantRepository.findById(tenantId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Tenant not found"));
  }

  private void validateUniqueKeys(List<TenantSettingEntryRequest> settings) {
    Set<String> seen = new HashSet<>();
    for (TenantSettingEntryRequest setting : settings) {
      String key = normalizeSettingKey(setting.key());
      if (!seen.add(key)) {
        throw validationError("settings", "Duplicate setting key: " + key);
      }
    }
  }

  private String normalizeSlug(String slug) {
    return requiredText(slug, "slug").toLowerCase(Locale.ROOT);
  }

  private String normalizeStatus(String status) {
    String normalized = requiredText(status, "status").toUpperCase(Locale.ROOT);
    if (!PATCHABLE_STATUSES.contains(normalized)) {
      throw validationError("status", "Status must be one of ACTIVE, SUSPENDED or ARCHIVED");
    }
    return normalized;
  }

  private String normalizeSettingKey(String key) {
    return requiredText(key, "key");
  }

  private String requiredText(String value, String field) {
    if (value == null || value.trim().isEmpty()) {
      throw validationError(field, field + " is required");
    }
    return value.trim();
  }

  private DomainException validationError(String field, String message) {
    return new DomainException(
        ErrorCode.BAD_REQUEST,
        message,
        List.of(ValidationError.of(field, message))
    );
  }

  private PageRequest pageRequest(int page, int size, Sort sort) {
    if (page < 0) {
      throw validationError("page", "page must be >= 0");
    }
    if (size <= 0 || size > 100) {
      throw validationError("size", "size must be between 1 and 100");
    }
    return PageRequest.of(page, size, sort);
  }

  private Map<String, Object> tenantSnapshot(Tenant tenant) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", tenant.getId());
    snapshot.put("name", tenant.getName());
    snapshot.put("slug", tenant.getSlug());
    snapshot.put("status", tenant.getStatus());
    snapshot.put("plan", tenant.getPlan());
    snapshot.put("contactEmail", tenant.getContactEmail());
    snapshot.put("createdAt", tenant.getCreatedAt());
    snapshot.put("updatedAt", tenant.getUpdatedAt());
    return snapshot;
  }

  private List<Map<String, Object>> settingsSnapshot(List<TenantSettings> settings) {
    return settings.stream()
        .map(setting -> {
          Map<String, Object> snapshot = new LinkedHashMap<>();
          snapshot.put("id", setting.getId());
          snapshot.put("key", setting.getSettingKey());
          snapshot.put("value", setting.getValue());
          snapshot.put("updatedAt", setting.getUpdatedAt());
          return snapshot;
        })
        .toList();
  }
}
