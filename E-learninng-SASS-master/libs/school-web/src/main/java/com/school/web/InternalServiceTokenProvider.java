package com.school.web;

public interface InternalServiceTokenProvider {
  String accessToken();

  boolean isConfigured();
}
