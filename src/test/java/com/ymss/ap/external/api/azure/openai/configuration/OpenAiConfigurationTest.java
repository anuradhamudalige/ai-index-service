package com.ymss.ap.external.api.azure.openai.configuration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("OpenAiConfiguration - Unit Tests")
class OpenAiConfigurationTest {

  @Test
  @DisplayName("default timeout values are initialized")
  void defaults_areInitialized() {
    OpenAiConfiguration configuration = new OpenAiConfiguration();

    assertEquals(60, configuration.getConnectionTimeoutSeconds());
    assertEquals(180, configuration.getResponseTimeoutSeconds());
  }
}

