package com.school.comm.repository;

import com.school.comm.domain.MediaObject;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaObjectRepository extends JpaRepository<MediaObject, String> {
  Optional<MediaObject> findByTenantIdAndId(String tenantId, String id);
}
