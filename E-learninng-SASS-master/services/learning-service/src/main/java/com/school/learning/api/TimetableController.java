package com.school.learning.api;

import com.school.core.paging.PageResult;
import com.school.learning.service.TimetableService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/timetable")
public class TimetableController {
  private final TimetableService timetableService;

  public TimetableController(TimetableService timetableService) {
    this.timetableService = timetableService;
  }

  @PostMapping("/slots")
  @PreAuthorize("hasRole('SCHOOL_ADMIN')")
  public ResponseEntity<TimetableSlotResponse> createSlot(@Valid @RequestBody CreateTimetableSlotRequest request) {
    TimetableSlotResponse response = timetableService.createSlot(request);
    URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
        .path("/timetable/slots/{id}")
        .buildAndExpand(response.id())
        .toUri();
    return ResponseEntity.created(location).body(response);
  }

  @GetMapping("/slots")
  @PreAuthorize("hasAnyRole('TEACHER','SCHOOL_ADMIN','DIRECTION')")
  public PageResult<TimetableSlotResponse> listSlots(
      @RequestParam(required = false) String classGroupId,
      @RequestParam(required = false) String weekDay,
      @RequestParam(required = false) String teacherId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return timetableService.listSlots(classGroupId, weekDay, teacherId, page, size);
  }

  @DeleteMapping("/slots/{id}")
  @PreAuthorize("hasRole('SCHOOL_ADMIN')")
  public ResponseEntity<Void> deleteSlot(@PathVariable String id) {
    timetableService.deleteSlot(id);
    return ResponseEntity.noContent().build();
  }
}
