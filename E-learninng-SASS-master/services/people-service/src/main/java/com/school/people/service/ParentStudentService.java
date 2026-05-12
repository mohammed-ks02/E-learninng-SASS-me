package com.school.people.service;

import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import com.school.core.error.ValidationError;
import com.school.core.paging.PageResult;
import com.school.people.api.CreateParentStudentLinkRequest;
import com.school.people.api.ParentStudentLinkResponse;
import com.school.people.api.ProfileResponse;
import com.school.people.domain.ParentStudentLink;
import com.school.people.domain.Profile;
import com.school.people.repository.ParentStudentLinkRepository;
import com.school.people.repository.ProfileRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ParentStudentService {
  private final ParentStudentLinkRepository parentStudentLinkRepository;
  private final ProfileRepository profileRepository;
  private final CurrentActorService currentActorService;
  private final ProfileAccessService profileAccessService;
  private final ProfileService profileService;
  private final OutboxService outboxService;

  public ParentStudentService(
      ParentStudentLinkRepository parentStudentLinkRepository,
      ProfileRepository profileRepository,
      CurrentActorService currentActorService,
      ProfileAccessService profileAccessService,
      ProfileService profileService,
      OutboxService outboxService
  ) {
    this.parentStudentLinkRepository = parentStudentLinkRepository;
    this.profileRepository = profileRepository;
    this.currentActorService = currentActorService;
    this.profileAccessService = profileAccessService;
    this.profileService = profileService;
    this.outboxService = outboxService;
  }

  @Transactional
  public ParentStudentLinkResponse linkParentToStudent(
      String parentId,
      String studentId,
      CreateParentStudentLinkRequest request
  ) {
    String tenantId = currentActorService.tenantId();
    Profile parent = profileService.requireProfile(parentId);
    Profile student = profileService.requireProfile(studentId);
    if (!"PARENT".equals(parent.getRole())) {
      throw new DomainException(ErrorCode.BAD_REQUEST, "Profile is not a parent");
    }
    if (!"STUDENT".equals(student.getRole())) {
      throw new DomainException(ErrorCode.BAD_REQUEST, "Profile is not a student");
    }
    if (parentStudentLinkRepository.existsByTenantIdAndParentIdAndStudentId(tenantId, parentId, studentId)) {
      throw new DomainException(ErrorCode.CONFLICT, "Parent-child link already exists");
    }

    ParentStudentLink saved = parentStudentLinkRepository.save(
        ParentStudentLink.create(tenantId, parentId, studentId, request.relationship())
    );
    outboxService.append(
        tenantId,
        "ParentStudentLink",
        saved.getId(),
        "PARENT_LINKED_TO_STUDENT",
        null,
        linkSnapshot(saved)
    );
    return ParentStudentLinkResponse.from(saved);
  }

  @Transactional(readOnly = true)
  public PageResult<ProfileResponse> listChildren(String parentId, int page, int size) {
    String tenantId = currentActorService.tenantId();
    profileService.requireProfile(parentId);
    profileAccessService.requireParentSelfOrAdmin(parentId);

    Page<ParentStudentLink> links = parentStudentLinkRepository.findAllByTenantIdAndParentId(
        tenantId,
        parentId,
        pageRequest(page, size)
    );
    List<String> studentIds = links.stream().map(ParentStudentLink::getStudentId).toList();
    if (studentIds.isEmpty()) {
      return PageResult.from(links, link -> null);
    }
    Map<String, Profile> profilesById = profileRepository.findAllByTenantIdAndIdIn(tenantId, studentIds).stream()
        .collect(java.util.stream.Collectors.toMap(Profile::getId, profile -> profile));

    return PageResult.from(
        links,
        link -> ProfileResponse.from(requireStudentProfile(profilesById, link.getStudentId()))
    );
  }

  private Profile requireStudentProfile(Map<String, Profile> profilesById, String studentId) {
    Profile profile = profilesById.get(studentId);
    if (profile == null) {
      throw new DomainException(ErrorCode.NOT_FOUND, "Student not found");
    }
    return profile;
  }

  private Map<String, Object> linkSnapshot(ParentStudentLink link) {
    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("id", link.getId());
    snapshot.put("tenantId", link.getTenantId());
    snapshot.put("parentId", link.getParentId());
    snapshot.put("studentId", link.getStudentId());
    snapshot.put("relationship", link.getRelationship());
    snapshot.put("createdAt", link.getCreatedAt());
    return snapshot;
  }

  private PageRequest pageRequest(int page, int size) {
    if (page < 0) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "page must be >= 0",
          List.of(ValidationError.of("page", "page must be >= 0"))
      );
    }
    if (size <= 0) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "size must be greater than 0",
          List.of(ValidationError.of("size", "size must be greater than 0"))
      );
    }
    if (size > 100) {
      throw new DomainException(
          ErrorCode.BAD_REQUEST,
          "Max page size is 100",
          List.of(ValidationError.of("size", "Max page size is 100"))
      );
    }
    return PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt"));
  }
}
