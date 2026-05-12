package com.school.comm.api;

import com.school.comm.service.AnnouncementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/announcements")
@Tag(name = "Announcements", description = "Announcement publishing")
public class AnnouncementController {
  private final AnnouncementService announcementService;

  public AnnouncementController(AnnouncementService announcementService) {
    this.announcementService = announcementService;
  }

  @PostMapping
  @PreAuthorize("hasAnyRole('SCHOOL_ADMIN','DIRECTION','TEACHER')")
  @Operation(summary = "Create announcement")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Announcement created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public AnnouncementResponse createAnnouncement(@Valid @RequestBody CreateAnnouncementRequest request) {
    return announcementService.createAnnouncement(request);
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('SCHOOL_ADMIN','DIRECTION','TEACHER','PARENT','STUDENT')")
  @Operation(summary = "List announcements")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Announcements returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination or filter"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResponse<AnnouncementResponse> listAnnouncements(
      @RequestParam(required = false) String targetClassId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return announcementService.listAnnouncements(targetClassId, page, size);
  }
}
