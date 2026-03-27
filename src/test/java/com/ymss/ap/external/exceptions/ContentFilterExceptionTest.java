package com.ymss.ap.external.exceptions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("ContentFilterException - Unit Tests")
class ContentFilterExceptionTest {

  @Test
  @DisplayName("message includes error code and filter type")
  void message_includesMetadata() {
    ContentFilterException ex = new ContentFilterException("filtered", "content_filter", "jailbreak_detected");

    assertEquals("content_filter", ex.getErrorCode());
    assertEquals("jailbreak_detected", ex.getFilterType());
    assertTrue(ex.getMessage().contains("filtered"));
    assertTrue(ex.getMessage().contains("content_filter"));
    assertTrue(ex.getMessage().contains("jailbreak_detected"));
  }
}

