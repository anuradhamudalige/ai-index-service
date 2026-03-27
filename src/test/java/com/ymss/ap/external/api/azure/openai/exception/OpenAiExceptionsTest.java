package com.ymss.ap.external.api.azure.openai.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

@DisplayName("OpenAI Exceptions - Unit Tests")
class OpenAiExceptionsTest {

  @Test
  @DisplayName("OpenAiTimeoutException exposes timeout and cause")
  void timeoutException_exposesFields() {
    RuntimeException cause = new RuntimeException("cause");
    OpenAiTimeoutException ex = new OpenAiTimeoutException("timeout", 120, cause);

    assertEquals("timeout", ex.getMessage());
    assertEquals(120L, ex.getTimeoutSeconds());
    assertSame(cause, ex.getCause());
  }

  @Test
  @DisplayName("OpenAiCircuitBreakerException constructors preserve message and cause")
  void circuitBreakerException_constructors() {
    OpenAiCircuitBreakerException first = new OpenAiCircuitBreakerException("open");
    RuntimeException cause = new RuntimeException("cause");
    OpenAiCircuitBreakerException second = new OpenAiCircuitBreakerException("open-2", cause);

    assertEquals("open", first.getMessage());
    assertEquals("open-2", second.getMessage());
    assertSame(cause, second.getCause());
  }
}

