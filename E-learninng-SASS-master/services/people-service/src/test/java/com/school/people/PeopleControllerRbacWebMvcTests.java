package com.school.people;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.school.core.constants.HeaderNames;
import com.school.core.constants.JwtClaimNames;
import com.school.core.paging.PageResult;
import com.school.people.api.ParentStudentController;
import com.school.people.api.ProfileController;
import com.school.people.api.ProfileResponse;
import com.school.people.api.TeacherAssignmentController;
import com.school.people.api.TeacherAssignmentResponse;
import com.school.people.config.SecurityConfig;
import com.school.people.service.ParentStudentService;
import com.school.people.service.ProfileService;
import com.school.people.service.TeacherAssignmentService;
import com.school.web.ApiErrorResponseWriter;
import com.school.web.InternalApiSecurityFilter;
import com.school.web.JsonAccessDeniedHandler;
import com.school.web.JsonAuthenticationEntryPoint;
import com.school.web.TenantAccessFilter;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(controllers = {
    ProfileController.class,
    ParentStudentController.class,
    TeacherAssignmentController.class
})
@Import({
    SecurityConfig.class,
    PeopleControllerRbacWebMvcTests.SecurityTestConfig.class
})
class PeopleControllerRbacWebMvcTests {
  private static final String TENANT_ID = "tenant_alpha";
  private static final String CORRELATION_ID = "01ARZ3NDEKTSV4RRFFQ69G5FAV";

  @Autowired
  private MockMvc mockMvc;

  @org.springframework.boot.test.mock.mockito.MockBean
  private ProfileService profileService;

  @org.springframework.boot.test.mock.mockito.MockBean
  private ParentStudentService parentStudentService;

  @org.springframework.boot.test.mock.mockito.MockBean
  private TeacherAssignmentService teacherAssignmentService;

  @Test
  void getProfileWithoutAuthenticationReturnsUnauthorized() throws Exception {
    mockMvc.perform(get("/profiles/{id}", "profile-1")
            .header(HeaderNames.TENANT_ID, TENANT_ID)
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));

    verifyNoInteractions(profileService);
  }

  @Test
  void getProfileWithUnsupportedRoleReturnsForbidden() throws Exception {
    mockMvc.perform(get("/profiles/{id}", "profile-1")
            .header(HeaderNames.TENANT_ID, TENANT_ID)
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID)
            .with(user("profile-sub", "LIBRARIAN")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));

    verifyNoInteractions(profileService);
  }

  @Test
  void getProfileWithSchoolAdminReturnsOk() throws Exception {
    when(profileService.getProfile("profile-1")).thenReturn(profileResponse("profile-1", "TEACHER"));

    mockMvc.perform(get("/profiles/{id}", "profile-1")
            .header(HeaderNames.TENANT_ID, TENANT_ID)
            .with(user("admin-sub", "SCHOOL_ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value("profile-1"));

    verify(profileService).getProfile("profile-1");
  }

  @Test
  void updateProfileWithUnsupportedRoleReturnsForbidden() throws Exception {
    mockMvc.perform(put("/profiles/{id}", "profile-1")
            .header(HeaderNames.TENANT_ID, TENANT_ID)
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID)
            .contentType(APPLICATION_JSON)
            .content(validUpdateProfileRequest())
            .with(user("profile-sub", "LIBRARIAN")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));

    verifyNoInteractions(profileService);
  }

  @Test
  void updateProfileWithStudentRoleReturnsOk() throws Exception {
    when(profileService.updateProfile(org.mockito.ArgumentMatchers.eq("profile-1"), org.mockito.ArgumentMatchers.any()))
        .thenReturn(profileResponse("profile-1", "STUDENT"));

    mockMvc.perform(put("/profiles/{id}", "profile-1")
            .header(HeaderNames.TENANT_ID, TENANT_ID)
            .contentType(APPLICATION_JSON)
            .content(validUpdateProfileRequest())
            .with(user("student-sub", "STUDENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value("profile-1"))
        .andExpect(jsonPath("$.role").value("STUDENT"));

    verify(profileService).updateProfile(org.mockito.ArgumentMatchers.eq("profile-1"), org.mockito.ArgumentMatchers.any());
  }

  @Test
  void listChildrenWithUnsupportedRoleReturnsForbidden() throws Exception {
    mockMvc.perform(get("/parents/{parentId}/children", "parent-1")
            .header(HeaderNames.TENANT_ID, TENANT_ID)
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID)
            .with(user("parent-sub", "LIBRARIAN")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));

    verifyNoInteractions(parentStudentService);
  }

  @Test
  void listChildrenWithParentRoleReturnsOk() throws Exception {
    when(parentStudentService.listChildren("parent-1", 0, 20))
        .thenReturn(new PageResult<>(List.of(profileResponse("student-1", "STUDENT")), 0, 20, 1, 1));

    mockMvc.perform(get("/parents/{parentId}/children", "parent-1")
            .header(HeaderNames.TENANT_ID, TENANT_ID)
            .with(user("parent-sub", "PARENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value("student-1"));

    verify(parentStudentService).listChildren("parent-1", 0, 20);
  }

  @Test
  void listTeacherAssignmentsWithUnsupportedRoleReturnsForbidden() throws Exception {
    mockMvc.perform(get("/teachers/{teacherId}/assignments", "teacher-1")
            .header(HeaderNames.TENANT_ID, TENANT_ID)
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID)
            .with(user("teacher-sub", "LIBRARIAN")))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));

    verifyNoInteractions(teacherAssignmentService);
  }

  @Test
  void listTeacherAssignmentsWithTeacherRoleReturnsOk() throws Exception {
    when(teacherAssignmentService.listAssignments("teacher-1", 0, 20))
        .thenReturn(new PageResult<>(List.of(teacherAssignmentResponse("assignment-1", "teacher-1")), 0, 20, 1, 1));

    mockMvc.perform(get("/teachers/{teacherId}/assignments", "teacher-1")
            .header(HeaderNames.TENANT_ID, TENANT_ID)
            .with(user("teacher-sub", "TEACHER")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].id").value("assignment-1"));

    verify(teacherAssignmentService).listAssignments("teacher-1", 0, 20);
  }

  private static RequestPostProcessor user(String subject, String role) {
    return jwt().jwt(jwt -> jwt
            .subject(subject)
            .claim(JwtClaimNames.TENANT_ID, TENANT_ID)
            .claim("realm_access", Map.of("roles", List.of(role))))
        .authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }

  private static ProfileResponse profileResponse(String profileId, String role) {
    Instant now = Instant.parse("2026-03-25T00:00:00Z");
    return new ProfileResponse(
        profileId,
        TENANT_ID,
        profileId + "-sub",
        role,
        "First",
        "Last",
        profileId + "@school.test",
        "+212600000001",
        null,
        "ACTIVE",
        now,
        now
    );
  }

  private static TeacherAssignmentResponse teacherAssignmentResponse(String assignmentId, String teacherId) {
    return new TeacherAssignmentResponse(
        assignmentId,
        TENANT_ID,
        teacherId,
        "class-group-1",
        "subject-1",
        "academic-year-1",
        Instant.parse("2026-03-25T00:00:00Z")
    );
  }

  private static String validUpdateProfileRequest() {
    return """
        {
          "firstName": "Alice",
          "lastName": "Alpha",
          "email": "alice@alpha.com",
          "phone": "+212600000001",
          "avatarMediaId": null,
          "status": "ACTIVE"
        }
        """;
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class SecurityTestConfig {
    @Bean
    ApiErrorResponseWriter apiErrorResponseWriter(com.fasterxml.jackson.databind.ObjectMapper objectMapper) {
      return new ApiErrorResponseWriter(objectMapper);
    }

    @Bean
    TenantAccessFilter tenantAccessFilter(ApiErrorResponseWriter errorResponseWriter) {
      return new TenantAccessFilter(errorResponseWriter);
    }

    @Bean
    InternalApiSecurityFilter internalApiSecurityFilter(ApiErrorResponseWriter errorResponseWriter) {
      return new InternalApiSecurityFilter(errorResponseWriter, "test-internal-secret");
    }

    @Bean
    AuthenticationEntryPoint authenticationEntryPoint(ApiErrorResponseWriter errorResponseWriter) {
      return new JsonAuthenticationEntryPoint(errorResponseWriter);
    }

    @Bean
    AccessDeniedHandler accessDeniedHandler(ApiErrorResponseWriter errorResponseWriter) {
      return new JsonAccessDeniedHandler(errorResponseWriter);
    }

    @Bean
    JwtDecoder jwtDecoder() {
      return token -> Jwt.withTokenValue(token)
          .header("alg", "none")
          .claim(JwtClaimNames.SUBJECT, "decoder-sub")
          .claim(JwtClaimNames.TENANT_ID, TENANT_ID)
          .build();
    }
  }
}
