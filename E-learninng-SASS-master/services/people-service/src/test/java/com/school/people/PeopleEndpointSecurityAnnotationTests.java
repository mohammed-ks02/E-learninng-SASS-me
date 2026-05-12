package com.school.people;

import static org.assertj.core.api.Assertions.assertThat;

import com.school.people.api.InternalActorProfileController;
import com.school.people.api.InternalParentChildrenController;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

class PeopleEndpointSecurityAnnotationTests {

  @Test
  void internalActorLookupRequiresInternalServiceRole() throws Exception {
    Method method = InternalActorProfileController.class.getMethod("getActor", String.class, String.class);

    assertThat(preAuthorizeValue(method)).isEqualTo("hasRole('INTERNAL_SERVICE')");
  }

  @Test
  void internalParentChildrenLookupRequiresInternalServiceRole() throws Exception {
    Method method = InternalParentChildrenController.class.getMethod("listChildren", String.class, String.class);

    assertThat(preAuthorizeValue(method)).isEqualTo("hasRole('INTERNAL_SERVICE')");
  }

  private String preAuthorizeValue(Method method) {
    PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
    assertThat(preAuthorize).isNotNull();
    return preAuthorize.value();
  }
}
