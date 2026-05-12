package com.school.comm.service;

import com.school.comm.api.ConversationResponse;
import com.school.comm.api.CreateConversationRequest;
import com.school.comm.api.MessageResponse;
import com.school.comm.api.PageResponse;
import com.school.comm.domain.Conversation;
import com.school.comm.domain.Message;
import com.school.comm.repository.ConversationRepository;
import com.school.comm.repository.MessageRepository;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConversationService {
  private final ConversationRepository conversationRepository;
  private final MessageRepository messageRepository;
  private final CurrentActorService currentActorService;
  private final PeopleDirectoryClient peopleDirectoryClient;
  private final RequestAuditContext requestAuditContext;
  private final OutboxService outboxService;

  public ConversationService(
      ConversationRepository conversationRepository,
      MessageRepository messageRepository,
      CurrentActorService currentActorService,
      PeopleDirectoryClient peopleDirectoryClient,
      RequestAuditContext requestAuditContext,
      OutboxService outboxService
  ) {
    this.conversationRepository = conversationRepository;
    this.messageRepository = messageRepository;
    this.currentActorService = currentActorService;
    this.peopleDirectoryClient = peopleDirectoryClient;
    this.requestAuditContext = requestAuditContext;
    this.outboxService = outboxService;
  }

  @Transactional
  public ConversationCreationResult createConversation(CreateConversationRequest request) {
    String tenantId = currentActorService.tenantId();
    String parentId = normalizeId(request.parentId(), "parentId");
    String teacherId = normalizeId(request.teacherId(), "teacherId");
    String studentId = normalizeId(request.studentId(), "studentId");
    String subject = trimToNull(request.subject());
    validateCreator(parentId, teacherId);

    return conversationRepository.findByTenantIdAndParentIdAndTeacherIdAndStudentId(
            tenantId,
            parentId,
            teacherId,
            studentId
        )
        .map(existing -> new ConversationCreationResult(ConversationResponse.from(existing), false))
        .orElseGet(() -> saveConversation(tenantId, parentId, teacherId, studentId, subject));
  }

  @Transactional(readOnly = true)
  public PageResponse<ConversationResponse> listConversations(int page, int size) {
    PageRequest pageable = pageRequest(page, size, conversationSort());
    String tenantId = currentActorService.tenantId();
    Page<Conversation> result;

    if (currentActorService.hasRole("SCHOOL_ADMIN")) {
      result = conversationRepository.findAllByTenantId(tenantId, pageable);
    } else if (currentActorService.hasRole("PARENT")) {
      result = conversationRepository.findAllByTenantIdAndParentId(tenantId, currentActorService.subject(), pageable);
    } else if (currentActorService.hasRole("TEACHER")) {
      result = conversationRepository.findAllByTenantIdAndTeacherId(tenantId, currentActorService.subject(), pageable);
    } else {
      throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
    }

    return PageResponse.from(result, ConversationResponse::from);
  }

  @Transactional(readOnly = true)
  public PageResponse<MessageResponse> listMessages(String conversationId, int page, int size) {
    Conversation conversation = requireVisibleConversation(conversationId);
    PageRequest pageable = pageRequest(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Page<Message> result = messageRepository.findAllByTenantIdAndConversationId(
        conversation.getTenantId(),
        conversation.getId(),
        pageable
    );
    return PageResponse.from(result, MessageResponse::from);
  }

  @Transactional(readOnly = true)
  public Conversation requireParticipantConversation(String conversationId) {
    Conversation conversation = requireConversation(conversationId);
    if (isParticipant(conversation)) {
      return conversation;
    }
    throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
  }

  @Transactional(readOnly = true)
  public Conversation requireVisibleConversation(String conversationId) {
    Conversation conversation = requireConversation(conversationId);
    if (currentActorService.hasRole("SCHOOL_ADMIN") || isParticipant(conversation)) {
      return conversation;
    }
    throw new DomainException(ErrorCode.FORBIDDEN, "Access denied");
  }

  private ConversationCreationResult saveConversation(
      String tenantId,
      String parentId,
      String teacherId,
      String studentId,
      String subject
  ) {
    Conversation conversation = Conversation.create(tenantId, parentId, teacherId, studentId, subject);
    try {
      Conversation saved = conversationRepository.save(conversation);
      outboxService.append(
          saved.getTenantId(),
          "Conversation",
          saved.getId(),
          "CONVERSATION_CREATED",
          null,
          conversationSnapshot(saved)
      );
      return new ConversationCreationResult(ConversationResponse.from(saved), true);
    } catch (DataIntegrityViolationException ex) {
      Conversation existing = conversationRepository.findByTenantIdAndParentIdAndTeacherIdAndStudentId(
              tenantId,
              parentId,
              teacherId,
              studentId
          )
          .orElseThrow(() -> ex);
      return new ConversationCreationResult(ConversationResponse.from(existing), false);
    }
  }

  private Conversation requireConversation(String conversationId) {
    return conversationRepository.findByTenantIdAndId(currentActorService.tenantId(), normalizeId(conversationId, "conversationId"))
        .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Conversation not found"));
  }

  private boolean isParticipant(Conversation conversation) {
    String subject = currentActorService.subject();
    return currentActorService.hasRole("PARENT") && subject.equals(conversation.getParentId())
        || currentActorService.hasRole("TEACHER") && subject.equals(conversation.getTeacherId());
  }

  private void validateCreator(String parentId, String teacherId) {
    String subject = currentActorService.subject();
    boolean allowed = currentActorService.hasRole("PARENT") && subject.equals(parentId)
        || currentActorService.hasRole("TEACHER") && subject.equals(teacherId);
    if (!allowed) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Conversation creator must be one of the participants");
    }
    String correlationId = requestAuditContext.correlationId();
    if (!peopleDirectoryClient.hasActorRole(currentActorService.tenantId(), parentId, "PARENT", correlationId)) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Parent does not belong to the tenant");
    }
    if (!peopleDirectoryClient.hasActorRole(currentActorService.tenantId(), teacherId, "TEACHER", correlationId)) {
      throw new DomainException(ErrorCode.FORBIDDEN, "Teacher does not belong to the tenant");
    }
  }

  private Map<String, Object> conversationSnapshot(Conversation conversation) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("parentId", conversation.getParentId());
    snapshot.put("teacherId", conversation.getTeacherId());
    snapshot.put("studentId", conversation.getStudentId());
    snapshot.put("subject", conversation.getSubject());
    snapshot.put("lastMessageAt", conversation.getLastMessageAt());
    snapshot.put("createdAt", conversation.getCreatedAt());
    return snapshot;
  }

  private PageRequest pageRequest(int page, int size, Sort sort) {
    if (page < 0) {
      throw validationError("page", "page must be >= 0");
    }
    if (size <= 0 || size > 100) {
      throw validationError("size", "size must be between 1 and 100");
    }
    return PageRequest.of(page, size, sort);
  }

  private Sort conversationSort() {
    return Sort.by(
        new Sort.Order(Sort.Direction.DESC, "lastMessageAt"),
        new Sort.Order(Sort.Direction.DESC, "createdAt")
    );
  }

  private String normalizeId(String value, String field) {
    String normalized = trimToNull(value);
    if (normalized == null) {
      throw validationError(field, field + " is required");
    }
    return normalized;
  }

  private String trimToNull(String value) {
    if (value == null || value.trim().isEmpty()) {
      return null;
    }
    return value.trim();
  }

  private DomainException validationError(String field, String message) {
    return new DomainException(ErrorCode.BAD_REQUEST, message, List.of(ValidationError.of(field, message)));
  }
}
