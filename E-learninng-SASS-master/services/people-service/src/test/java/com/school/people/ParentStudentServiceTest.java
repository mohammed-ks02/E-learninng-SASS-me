package com.school.people;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.school.core.paging.PageResult;
import com.school.people.api.ProfileResponse;
import com.school.people.domain.ParentStudentLink;
import com.school.people.domain.Profile;
import com.school.people.repository.ParentStudentLinkRepository;
import com.school.people.repository.ProfileRepository;
import com.school.people.service.CurrentActorService;
import com.school.people.service.OutboxService;
import com.school.people.service.ParentStudentService;
import com.school.people.service.ProfileAccessService;
import com.school.people.service.ProfileService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class ParentStudentServiceTest {
  private static final String TENANT_ID = "01ARZ3NDEKTSV4RRFFQ69G5FAV";
  private static final String PARENT_ID = "01ARZ3NDEKTSV4RRFFQ69G5FAW";
  private static final String STUDENT_1 = "01ARZ3NDEKTSV4RRFFQ69G5FAX";
  private static final String STUDENT_2 = "01ARZ3NDEKTSV4RRFFQ69G5FAY";

  @Mock
  private ParentStudentLinkRepository parentStudentLinkRepository;

  @Mock
  private ProfileRepository profileRepository;

  @Mock
  private CurrentActorService currentActorService;

  @Mock
  private ProfileAccessService profileAccessService;

  @Mock
  private ProfileService profileService;

  @Mock
  private OutboxService outboxService;

  @InjectMocks
  private ParentStudentService parentStudentService;

  @Test
  void listChildrenLoadsProfilesInBulkAndPreservesLinkOrder() {
    ParentStudentLink firstLink = ParentStudentLink.create(TENANT_ID, PARENT_ID, STUDENT_1, "mother");
    ParentStudentLink secondLink = ParentStudentLink.create(TENANT_ID, PARENT_ID, STUDENT_2, "father");
    Profile secondStudent = profile(STUDENT_2, "Beta");
    Profile firstStudent = profile(STUDENT_1, "Alpha");

    when(currentActorService.tenantId()).thenReturn(TENANT_ID);
    when(parentStudentLinkRepository.findAllByTenantIdAndParentId(eq(TENANT_ID), eq(PARENT_ID), any(PageRequest.class)))
        .thenReturn(new PageImpl<>(List.of(firstLink, secondLink), PageRequest.of(0, 20), 2));
    when(profileRepository.findAllByTenantIdAndIdIn(TENANT_ID, List.of(STUDENT_1, STUDENT_2)))
        .thenReturn(List.of(secondStudent, firstStudent));

    PageResult<ProfileResponse> result = parentStudentService.listChildren(PARENT_ID, 0, 20);

    assertThat(result.content()).extracting(ProfileResponse::id).containsExactly(STUDENT_1, STUDENT_2);
    verify(profileService).requireProfile(PARENT_ID);
    verify(profileAccessService).requireParentSelfOrAdmin(PARENT_ID);
    verify(profileRepository).findAllByTenantIdAndIdIn(TENANT_ID, List.of(STUDENT_1, STUDENT_2));
    verify(profileRepository, never()).findByTenantIdAndId(any(), any());
  }

  private Profile profile(String id, String firstName) {
    Profile profile = Profile.create(
        TENANT_ID,
        id + "-sub",
        "STUDENT",
        firstName,
        "Student",
        firstName.toLowerCase() + "@school.test",
        null,
        null,
        "ACTIVE"
    );
    org.springframework.test.util.ReflectionTestUtils.setField(profile, "id", id);
    return profile;
  }
}
