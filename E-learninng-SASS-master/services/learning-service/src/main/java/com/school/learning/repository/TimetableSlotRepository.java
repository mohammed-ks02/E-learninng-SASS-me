package com.school.learning.repository;

import com.school.learning.domain.TimetableSlot;
import java.time.LocalTime;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimetableSlotRepository extends JpaRepository<TimetableSlot, String> {
  long countByTenantIdAndTeacherIdAndDayOfWeekAndEndTimeGreaterThanAndStartTimeLessThan(
      String tenantId,
      String teacherId,
      String dayOfWeek,
      LocalTime startTime,
      LocalTime endTime
  );

  long countByTenantIdAndClassGroupIdAndDayOfWeekAndEndTimeGreaterThanAndStartTimeLessThan(
      String tenantId,
      String classGroupId,
      String dayOfWeek,
      LocalTime startTime,
      LocalTime endTime
  );

  long countByTenantIdAndRoomAndDayOfWeekAndEndTimeGreaterThanAndStartTimeLessThan(
      String tenantId,
      String room,
      String dayOfWeek,
      LocalTime startTime,
      LocalTime endTime
  );

  Page<TimetableSlot> findAllByTenantIdAndClassGroupIdAndDayOfWeek(
      String tenantId,
      String classGroupId,
      String dayOfWeek,
      Pageable pageable
  );

  Page<TimetableSlot> findAllByTenantIdAndTeacherId(String tenantId, String teacherId, Pageable pageable);

  Optional<TimetableSlot> findByTenantIdAndId(String tenantId, String id);
}
