package com.school.comm.api;

import com.school.comm.service.NotificationService;
import com.school.web.InternalTenantClaimResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Notifications", description = "Notification delivery and read state")
public class NotificationController {
  private final NotificationService notificationService;

  public NotificationController(NotificationService notificationService) {
    this.notificationService = notificationService;
  }

  @PostMapping("/internal/notifications")
  @PreAuthorize("hasRole('INTERNAL_SERVICE')")
  @Operation(summary = "Create internal notification")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Notification created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Internal secret required")
  })
  public NotificationResponse createInternalNotification(
      @Valid @RequestBody InternalNotificationRequest request,
      Authentication authentication
  ) {
    InternalNotificationRequest securedRequest = request;
    if (authentication instanceof JwtAuthenticationToken jwtAuthenticationToken) {
      String tenantId = InternalTenantClaimResolver.requireMatchingTenant(jwtAuthenticationToken, request.tenantId());
      securedRequest = new InternalNotificationRequest(
          tenantId,
          request.recipientId(),
          request.type(),
          request.title(),
          request.body(),
          request.entityType(),
          request.entityId()
      );
    }
    return notificationService.createInternalNotification(securedRequest);
  }

  @GetMapping("/notifications")
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "List notifications")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Notifications returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResponse<NotificationResponse> listNotifications(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return notificationService.listVisibleNotifications(page, size);
  }

  @PatchMapping("/notifications/{id}/read")
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "Mark notification as read")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Notification updated"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Notification not found")
  })
  public NotificationResponse markRead(@PathVariable String id) {
    return notificationService.markRead(id);
  }

  @PatchMapping("/notifications/read-all")
  @PreAuthorize("isAuthenticated()")
  @Operation(summary = "Mark all notifications as read")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Notifications updated"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public int markAllRead() {
    return notificationService.markAllRead();
  }
}
