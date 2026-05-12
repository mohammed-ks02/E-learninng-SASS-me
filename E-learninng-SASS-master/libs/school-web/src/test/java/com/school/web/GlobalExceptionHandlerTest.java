package com.school.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.school.core.constants.HeaderNames;
import com.school.core.error.DomainException;
import com.school.core.error.ErrorCode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.FakeController.class)
@AutoConfigureMockMvc(addFilters = false)
@ContextConfiguration(classes = GlobalExceptionHandlerTest.TestApplication.class)
@Import({
    GlobalExceptionHandler.class,
    GlobalExceptionHandlerTest.ValidationConfig.class,
    GlobalExceptionHandlerTest.FakeController.class
})
class GlobalExceptionHandlerTest {
  private static final String CORRELATION_ID = "01ARZ3NDEKTSV4RRFFQ69G5FAV";

  @Autowired
  private MockMvc mockMvc;

  @AfterEach
  void tearDown() {
    MDC.clear();
    TenantContextHolder.clear();
  }

  @Test
  void handlesDomainException() throws Exception {
    mockMvc.perform(get("/fake/domain")
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONFLICT"))
        .andExpect(jsonPath("$.message").value("Conflict raised by fake controller"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));
  }

  @Test
  void handlesMethodArgumentNotValidException() throws Exception {
    mockMvc.perform(post("/fake/method-validation")
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"name":""}
                """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.message").value("Validation failed"))
        .andExpect(jsonPath("$.validationErrors[0].field").value("name"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));
  }

  @Test
  void handlesConstraintViolationException() throws Exception {
    mockMvc.perform(get("/fake/constraint")
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
        .andExpect(jsonPath("$.message").value("Validation failed"))
        .andExpect(jsonPath("$.validationErrors[0].field").value("value"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));
  }

  @Test
  void handlesAccessDeniedException() throws Exception {
    mockMvc.perform(get("/fake/access-denied")
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
        .andExpect(jsonPath("$.message").value("Access denied"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));
  }

  @Test
  void handlesNoResourceFoundException() throws Exception {
    mockMvc.perform(get("/fake/missing")
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NOT_FOUND"))
        .andExpect(jsonPath("$.message").value("Resource not found"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));
  }

  @Test
  void handlesGenericExceptionWithoutLeakingMessage() throws Exception {
    mockMvc.perform(get("/fake/boom")
            .header(HeaderNames.CORRELATION_ID, CORRELATION_ID))
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
        .andExpect(jsonPath("$.message").value("Internal server error"))
        .andExpect(jsonPath("$.correlationId").value(CORRELATION_ID));
  }

  @Test
  void tenantContextHolderGetOrThrowFailsOutsideFilter() {
    assertThatThrownBy(TenantContextHolder::getOrThrow)
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("No tenant in context — request not processed by RequestContextFilter");
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class ValidationConfig {
    @Bean
    @Primary
    LocalValidatorFactoryBean validator() {
      return new LocalValidatorFactoryBean();
    }
  }

  @SpringBootConfiguration
  @EnableAutoConfiguration
  static class TestApplication {}

  @RestController
  @RequestMapping("/fake")
  static class FakeController {
    private final Validator validator;

    FakeController(Validator validator) {
      this.validator = validator;
    }

    @GetMapping("/domain")
    void domain() {
      throw new DomainException(ErrorCode.CONFLICT, "Conflict raised by fake controller");
    }

    @PostMapping("/method-validation")
    void methodValidation(@jakarta.validation.Valid @RequestBody CreatePayload payload) {
      // no-op
    }

    @GetMapping("/constraint")
    void constraint() {
      Set<ConstraintViolation<ConstraintPayload>> violations =
          validator.validate(new ConstraintPayload(""));
      throw new ConstraintViolationException(violations);
    }

    @GetMapping("/access-denied")
    void accessDenied() {
      throw new AccessDeniedException("Denied");
    }

    @GetMapping("/missing")
    void missing() throws NoResourceFoundException {
      throw new NoResourceFoundException(HttpMethod.GET, "/fake/missing");
    }

    @GetMapping("/boom")
    void boom() {
      throw new IllegalStateException("sensitive detail");
    }
  }

  static class CreatePayload {
    @NotBlank
    private String name;

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }
  }

  static class ConstraintPayload {
    @NotBlank
    private final String value;

    ConstraintPayload(String value) {
      this.value = value;
    }

    public String getValue() {
      return value;
    }
  }
}
