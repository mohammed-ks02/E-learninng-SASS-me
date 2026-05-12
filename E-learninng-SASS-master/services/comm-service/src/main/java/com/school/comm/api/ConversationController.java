package com.school.comm.api;

import com.school.comm.service.ConversationCreationResult;
import com.school.comm.service.ConversationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/conversations")
@Tag(name = "Conversations", description = "Parent-teacher messaging")
public class ConversationController {
  private final ConversationService conversationService;

  public ConversationController(ConversationService conversationService) {
    this.conversationService = conversationService;
  }

  @PostMapping
  @PreAuthorize("hasAnyRole('PARENT','TEACHER')")
  @Operation(summary = "Create or return a conversation")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Conversation created"),
      @ApiResponse(responseCode = "200", description = "Existing conversation returned"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public ResponseEntity<ConversationResponse> createConversation(@Valid @RequestBody CreateConversationRequest request) {
    ConversationCreationResult result = conversationService.createConversation(request);
    return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.response());
  }

  @GetMapping
  @PreAuthorize("hasAnyRole('PARENT','TEACHER','SCHOOL_ADMIN')")
  @Operation(summary = "List visible conversations")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Conversations returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied")
  })
  public PageResponse<ConversationResponse> listConversations(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return conversationService.listConversations(page, size);
  }

  @GetMapping("/{id}/messages")
  @PreAuthorize("hasAnyRole('PARENT','TEACHER','SCHOOL_ADMIN')")
  @Operation(summary = "List messages for a conversation")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Messages returned"),
      @ApiResponse(responseCode = "400", description = "Invalid pagination"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Conversation not found")
  })
  public PageResponse<MessageResponse> listMessages(
      @PathVariable String id,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size
  ) {
    return conversationService.listMessages(id, page, size);
  }
}
