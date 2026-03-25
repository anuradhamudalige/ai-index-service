package com.ymss.ap.external.api.azure.openai;

import com.ymss.ap.application.files.configuration.SqlParserProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Rate limiter for controlling concurrent OpenAI API calls using a semaphore.
 * Prevents overwhelming Azure OpenAI with too many simultaneous requests.
 */
@Slf4j
@Component
public class OpenAiRateLimiter {
  private final Semaphore semaphore;
  private final long waitTimeoutSeconds;

  public OpenAiRateLimiter(SqlParserProperties sqlParserProperties) {
    int maxConcurrentCalls = sqlParserProperties.getMaxConcurrentOpenaiCalls();
    this.waitTimeoutSeconds = sqlParserProperties.getOpenaiSemaphoreWaitTimeoutSeconds();
    this.semaphore = new Semaphore(maxConcurrentCalls, true); // Fair semaphore
    log.info("OpenAI rate limiter initialized with {} max concurrent calls, {} seconds timeout",
      maxConcurrentCalls, waitTimeoutSeconds);
  }

  /**
   * Acquire a slot for making an OpenAI API call.
   * Blocks until a slot is available or timeout is reached.
   *
   * @throws InterruptedException     if interrupted while waiting
   * @throws OpenAiRateLimitException if timeout is reached before acquiring a slot
   */
  public void acquireSlot() throws InterruptedException {
    int availablePermits = semaphore.availablePermits();
    int queueLength = semaphore.getQueueLength();

    if (availablePermits == 0) {
      log.debug("OpenAI rate limiter: all slots occupied, waiting for available slot. Queue length: {}", queueLength);
    }

    boolean acquired = semaphore.tryAcquire(waitTimeoutSeconds, TimeUnit.SECONDS);

    if (!acquired) {
      log.error("Failed to acquire OpenAI API slot within {} seconds. Queue length: {}",
        waitTimeoutSeconds, queueLength);
      throw new OpenAiRateLimitException(
        String.format("Timeout waiting for OpenAI API slot after %d seconds", waitTimeoutSeconds));
    }

    log.debug("OpenAI API slot acquired. Available slots: {}", semaphore.availablePermits());
  }

  /**
   * Release a slot after completing an OpenAI API call.
   */
  public void releaseSlot() {
    semaphore.release();
    log.debug("OpenAI API slot released. Available slots: {}", semaphore.availablePermits());
  }

  /**
   * Get the current number of available slots.
   *
   * @return number of available permits
   */
  public int getAvailableSlots() {
    return semaphore.availablePermits();
  }

  /**
   * Get the approximate number of threads waiting to acquire a slot.
   *
   * @return queue length
   */
  public int getQueueLength() {
    return semaphore.getQueueLength();
  }

  /**
   * Exception thrown when unable to acquire an OpenAI API slot within the timeout period.
   */
  public static class OpenAiRateLimitException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public OpenAiRateLimitException(String message) {
      super(message);
    }
  }
}
