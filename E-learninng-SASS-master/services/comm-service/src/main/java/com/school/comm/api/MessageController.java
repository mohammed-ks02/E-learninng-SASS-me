package com.school.comm.api;

import com.school.comm.service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/conversations/{conversationId}/messages")
@Tag(name = "Messages", description = "Conversation messages")
public class MessageController {
  private final MessageService messageService;

  public MessageController(MessageService messageService) {
    this.messageService = messageService;
  }

  @PostMapping
  @PreAuthorize("hasAnyRole('PARENT','TEACHER')")
  @Operation(summary = "Post a message to a conversation")
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Message created"),
      @ApiResponse(responseCode = "400", description = "Validation error"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Conversation not found")
  })
  public ResponseEntity<MessageResponse> createMessage(
      @PathVariable String conversationId,
      @Valid @RequestBody CreateMessageRequest request
  ) {
    return ResponseEntity.status(HttpStatus.CREATED).body(messageService.createMessage(conversationId, request));
  }

  @PatchMapping("/{messageId}/read")
  @PreAuthorize("hasAnyRole('PARENT','TEACHER')")
  @Operation(summary = "Mark a message as read")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Message updated"),
      @ApiResponse(responseCode = "403", description = "Access denied"),
      @ApiResponse(responseCode = "404", description = "Message not found")
  })
  public MessageResponse markRead(
      @PathVariable String conversationId,
      @PathVariable String messageId
  ) {
    return messageService.markRead(conversationId, messageId);
  }
}
