package com.school.comm.api;

import com.school.comm.service.NotificationPreferenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications/preferences")
@Tag(name = "Notification Preferences", description = "Current user notification preferences")
public class NotificationPreferenceController {
  private final NotificationPreferenceService notificationPreferenceService;

  public NotificationPreferenceController(NotificationPreferenceService notificationPreferenceService) {
    this.notificationPreferenceService = notificationPreferenceService;
  }

  @GetMapping
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "List preferences for the current user")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Preferences returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResponse<NotificationPreferenceResponse> listPreferences(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return notificationPreferenceService.listPreferences(page, size);
  }

  @PutMapping
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "Upsert preferences for the current user")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Preferences updated"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public List<NotificationPreferenceResponse> updatePreferences(
      @Valid @RequestBody List<@Valid NotificationPreferenceRequest> request
  ) {
    return notificationPreferenceService.updatePreferences(request);
  }
}
