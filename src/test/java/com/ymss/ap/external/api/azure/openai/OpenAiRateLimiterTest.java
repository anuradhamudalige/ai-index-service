package com.ymss.ap.external.api.azure.openai;

import com.ymss.ap.application.files.configuration.SqlParserProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OpenAiRateLimiter - Unit Tests")
class OpenAiRateLimiterTest {

  @Test
  @DisplayName("acquireSlot and releaseSlot update permit counts")
  void acquireAndReleaseSlot_updatesAvailablePermits() throws InterruptedException {
    SqlParserProperties properties = new SqlParserProperties();
    properties.setMaxConcurrentOpenaiCalls(1);
    properties.setOpenaiSemaphoreWaitTimeoutSeconds(1);

    OpenAiRateLimiter limiter = new OpenAiRateLimiter(properties);

    assertEquals(1, limiter.getAvailableSlots());

    limiter.acquireSlot();
    assertEquals(0, limiter.getAvailableSlots());

    limiter.releaseSlot();
    assertEquals(1, limiter.getAvailableSlots());
  }

  @Test
  @DisplayName("acquireSlot throws when timeout is reached")
  void acquireSlot_whenTimeoutReached_throwsRateLimitException() throws InterruptedException {
    SqlParserProperties properties = new SqlParserProperties();
    properties.setMaxConcurrentOpenaiCalls(1);
    properties.setOpenaiSemaphoreWaitTimeoutSeconds(0);

    OpenAiRateLimiter limiter = new OpenAiRateLimiter(properties);
    limiter.acquireSlot();

    OpenAiRateLimiter.OpenAiRateLimitException ex = assertThrows(
      OpenAiRateLimiter.OpenAiRateLimitException.class,
      limiter::acquireSlot
    );

    assertTrue(ex.getMessage().contains("Timeout waiting for OpenAI API slot"));
  }
}

