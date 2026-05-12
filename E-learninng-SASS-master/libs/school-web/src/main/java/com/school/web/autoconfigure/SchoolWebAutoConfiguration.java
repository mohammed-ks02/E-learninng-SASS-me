package com.school.web.autoconfigure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.web.AuditClient;
import com.school.web.AuditClientProperties;
import com.school.web.ApiErrorResponseWriter;
import com.school.web.GlobalExceptionHandler;
import com.school.web.InternalApiSecurityFilter;
import com.school.web.InternalServiceAuthProperties;
import com.school.web.InternalServiceTokenProvider;
import com.school.web.JsonAccessDeniedHandler;
import com.school.web.JsonAuthenticationEntryPoint;
import com.school.web.KeycloakInternalServiceTokenProvider;
import com.school.web.OutboxEventRepository;
import com.school.web.OutboxPublisher;
import com.school.web.RequestContextFilter;
import com.school.web.TenantAccessFilter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@AutoConfiguration
@EnableScheduling
@EnableConfigurationProperties({
    AuditClientProperties.class,
    InternalServiceAuthProperties.class
})
public class SchoolWebAutoConfiguration {
  @Bean
  @ConditionalOnMissingBean
  public RequestContextFilter schoolRequestContextFilter() {
    return new RequestContextFilter();
  }

  @Bean
  @ConditionalOnMissingBean(name = "requestContextFilterRegistration")
  public FilterRegistrationBean<RequestContextFilter> requestContextFilterRegistration(
      RequestContextFilter schoolRequestContextFilter
  ) {
    FilterRegistrationBean<RequestContextFilter> registration = new FilterRegistrationBean<>();
    registration.setFilter(schoolRequestContextFilter);
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
    return registration;
  }

  @Bean
  @ConditionalOnMissingBean
  public ApiErrorResponseWriter apiErrorResponseWriter(ObjectMapper objectMapper) {
    return new ApiErrorResponseWriter(objectMapper);
  }

  @Bean
  @ConditionalOnMissingBean
  public TenantAccessFilter tenantAccessFilter(ApiErrorResponseWriter errorResponseWriter) {
    return new TenantAccessFilter(errorResponseWriter);
  }

  @Bean
  @ConditionalOnMissingBean
  public InternalApiSecurityFilter internalApiSecurityFilter(ApiErrorResponseWriter errorResponseWriter) {
    return new InternalApiSecurityFilter(errorResponseWriter);
  }

  @Bean
  @ConditionalOnMissingBean
  public InternalServiceTokenProvider internalServiceTokenProvider(
      ObjectProvider<RestClient.Builder> restClientBuilderProvider,
      InternalServiceAuthProperties properties,
      Environment environment
  ) {
    RestClient.Builder builder = restClientBuilderProvider.getIfAvailable(RestClient::builder);
    return new KeycloakInternalServiceTokenProvider(
        builder.build(),
        properties,
        environment.getProperty("spring.security.oauth2.resourceserver.jwt.issuer-uri")
    );
  }

  @Bean
  @ConditionalOnMissingBean(AuthenticationEntryPoint.class)
  public AuthenticationEntryPoint authenticationEntryPoint(ApiErrorResponseWriter errorResponseWriter) {
    return new JsonAuthenticationEntryPoint(errorResponseWriter);
  }

  @Bean
  @ConditionalOnMissingBean(AccessDeniedHandler.class)
  public AccessDeniedHandler accessDeniedHandler(ApiErrorResponseWriter errorResponseWriter) {
    return new JsonAccessDeniedHandler(errorResponseWriter);
  }

  @Bean
  @ConditionalOnMissingBean
  public GlobalExceptionHandler globalExceptionHandler() {
    return new GlobalExceptionHandler();
  }

  @Bean
  @ConditionalOnMissingBean
  public AuditClient auditClient(
      ObjectProvider<RestClient.Builder> restClientBuilderProvider,
      AuditClientProperties properties,
      InternalServiceTokenProvider tokenProvider,
      Environment environment
  ) {
    RestClient.Builder builder = restClientBuilderProvider.getIfAvailable(RestClient::builder);
    builder.requestFactory(auditClientRequestFactory(properties));
    return new AuditClient(
        builder.baseUrl(properties.getBaseUrl()).build(),
        properties,
        environment.getProperty("spring.application.name"),
        tokenProvider
    );
  }

  @Bean
  @ConditionalOnClass(KafkaTemplate.class)
  @ConditionalOnSingleCandidate(OutboxEventRepository.class)
  @ConditionalOnProperty(name = "school.kafka.enabled", havingValue = "true")
  @ConditionalOnMissingBean
  public OutboxPublisher outboxPublisher(
      KafkaTemplate<String, String> kafkaTemplate,
      OutboxEventRepository outboxEventRepository,
      ObjectMapper objectMapper
  ) {
    return new OutboxPublisher(kafkaTemplate, outboxEventRepository, objectMapper);
  }

  private static SimpleClientHttpRequestFactory auditClientRequestFactory(AuditClientProperties properties) {
    SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
    requestFactory.setConnectTimeout(properties.getConnectTimeout());
    requestFactory.setReadTimeout(properties.getReadTimeout());
    return requestFactory;
  }
}
