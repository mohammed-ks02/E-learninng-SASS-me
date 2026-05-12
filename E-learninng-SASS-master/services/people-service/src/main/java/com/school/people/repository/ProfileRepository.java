package com.school.people.repository;

import com.school.people.domain.Profile;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileRepository extends JpaRepository<Profile, String> {
  Optional<Profile> findByTenantIdAndId(String tenantId, String id);

  Optional<Profile> findByTenantIdAndKeycloakUserId(String tenantId, String keycloakUserId);

  List<Profile> findAllByTenantIdAndIdIn(String tenantId, Collection<String> ids);

  Page<Profile> findAllByTenantId(String tenantId, Pageable pageable);

  Page<Profile> findAllByTenantIdAndRole(String tenantId, String role, Pageable pageable);
}
