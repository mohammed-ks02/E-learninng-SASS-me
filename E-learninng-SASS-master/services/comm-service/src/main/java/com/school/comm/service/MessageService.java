package com.school.comm.service;

import com.school.comm.api.CreateMessageRequest;
import com.school.comm.api.MessageResponse;
import com.school.comm.domain.Conversation;
import com.school.comm.domain.MediaObject;
import com.school.comm.domain.Message;
import com.school.comm.repository.MediaObjectRepository;
import com.school.comm.repository.MessageRepository;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MessageService {
  private static final String MESSAGE_RECEIVED = "MESSAGE_RECEIVED";

  private final ConversationService conversationService;
  private final MessageRepository messageRepository;
  private final MediaObjectRepository mediaObjectRepository;
  private final NotificationService notificationService;
  private final NotificationPreferenceService notificationPreferenceService;
  private final OutboxService outboxService;
  private final CurrentActorService currentActorService;

  public MessageService(
      ConversationService conversationService,
      MessageRepository messageRepository,
      MediaObjectRepository mediaObjectRepository,
      NotificationService notificationService,
      NotificationPreferenceService notificationPreferenceService,
      OutboxService outboxService,
      CurrentActorService currentActorService
  ) {
    this.conversationService = conversationService;
    this.messageRepository = messageRepository;
    this.mediaObjectRepository = mediaObjectRepository;
    this.notificationService = notificationService;
    this.notificationPreferenceService = notificationPreferenceService;
    this.outboxService = outboxService;
    this.currentActorService = currentActorService;
  }

  @Transactional
  public MessageResponse createMessage(String conversationId, CreateMessageRequest request) {
    Conversation conversation = conversationService.requireParticipantConversation(conversationId);
    SenderContext sender = resolveSender(conversation);
    MediaObject mediaObject = requireMediaIfPresent(conversation.getTenantId(), request.mediaId());

    Message message = messageRepository.save(Message.create(
        conversation.getTenantId(),
        conversation.getId(),
        sender.senderId(),
        sender.senderRole(),
        request.body(),
        mediaObject == null ? null : mediaObject.getId()
    ));
    conversation.touchLastMessageAt(message.getCreatedAt() == null ? Instant.now() : message.getCreatedAt());

    outboxService.append(
        message.getTenantId(),
        "Message",
        message.getId(),
        "MESSAGE_SENT",
        null,
        messageSnapshot(message)
    );

    if (notificationPreferenceService.allowsInApp(message.getTenantId(), sender.recipientId(), MESSAGE_RECEIVED)) {
      notificationService.createNotification(
          message.getTenantId(),
          sender.recipientId(),
          MESSAGE_RECEIVED,
          conversation.getSubject() == null ? "New message" : conversation.getSubject(),
          message.getBody(),
          "Conversation",
          conversation.getId()
      );
    }

    return MessageResponse.from(message);
  }

  @Transactional
  public MessageResponse markRead(String conversationId, String messageId) {
    Conversation conversation = conversationService.requireParticipantConversation(conversationId);
    Message message = messageRepository.findByTenantIdAndConversationIdAndId(
            conversation.getTenantId(),
            conversation.getId(),
            normalizeId(messageId)
        )
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Message not found"));

    Map<String, Object> before = messageSnapshot(message);
    if (message.markRead()) {
      outboxService.append(
          message.getTenantId(),
          "Message",
          message.getId(),
          "MESSAGE_READ",
          before,
          messageSnapshot(message)
      );
    }

    return MessageResponse.from(message);
  }

  private SenderContext resolveSender(Conversation conversation) {
    String senderId = currentActorService.subject();
    if (currentActorService.hasRole("PARENT") && senderId.equals(conversation.getParentId())) {
      return new SenderContext(senderId, "PARENT", conversation.getTeacherId());
    }
    if (currentActorService.hasRole("TEACHER") && senderId.equals(conversation.getTeacherId())) {
      return new SenderContext(senderId, "TEACHER", conversation.getParentId());
    }
    throw new DomainException(ErrorCode.FORBIDDEN, "Only conversation participants can send messages");
  }

  private MediaObject requireMediaIfPresent(String tenantId, String mediaId) {
    String normalizedMediaId = trimToNull(mediaId);
    if (normalizedMediaId == null) {
      return null;
    }
    return mediaObjectRepository.findByTenantIdAndId(tenantId, normalizedMediaId)
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Media not found"));
  }

  private Map<String, Object> messageSnapshot(Message message) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("conversationId", message.getConversationId());
    snapshot.put("senderId", message.getSenderId());
    snapshot.put("senderRole", message.getSenderRole());
    snapshot.put("body", message.getBody());
    snapshot.put("mediaId", message.getMediaId());
    snapshot.put("readAt", message.getReadAt());
    snapshot.put("createdAt", message.getCreatedAt());
    return snapshot;
  }

  private String normalizeId(String value) {
    String normalized = trimToNull(value);
    if (normalized == null) {
      throw new DomainException(ErrorCode.BAD_REQUEST, "messageId is required");
    }
    return normalized;
  }

  private String trimToNull(String value) {
    if (value == null || value.trim().isEmpty()) {
      return null;
    }
    return value.trim();
  }

  private record SenderContext(String senderId, String senderRole, String recipientId) {
  }
}
