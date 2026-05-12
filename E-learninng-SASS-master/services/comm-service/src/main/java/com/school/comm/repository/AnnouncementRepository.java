package com.school.comm.repository;

import com.school.comm.domain.Announcement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, String> {
  Page<Announcement> findAllByTenantId(String tenantId, Pageable pageable);

  Page<Announcement> findAllByTenantIdAndPublishedTrueAndScope(String tenantId, String scope, Pageable pageable);

  @Query("""
      select a
      from Announcement a
      where a.tenantId = :tenantId
        and a.published = true
        and (a.scope = 'SCHOOL' or a.targetClassId = :targetClassId)
      """)
  Page<Announcement> findVisibleForClass(
      @Param("tenantId") String tenantId,
      @Param("targetClassId") String targetClassId,
      Pageable pageable
  );
}
