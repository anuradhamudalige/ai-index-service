package com.ymss.ap.external.api.azure.openai;

import com.ymss.ap.external.api.azure.openai.exception.OpenAiCircuitBreakerException;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Circuit breaker for Azure OpenAI API calls.
 * Prevents cascading failures by opening the circuit after consecutive failures.
 * <p>
 * States:
 * - CLOSED: Normal operation, requests pass through
 * - OPEN: Too many failures, requests are rejected immediately
 * - HALF_OPEN: Testing if service has recovered
 */
@Slf4j
@Component
public class OpenAiCircuitBreaker {

  private static final int FAILURE_THRESHOLD = 10; // Open circuit after 10 consecutive failures
  private static final long COOLDOWN_PERIOD_MS = 60000; // Wait 60 seconds before trying again
  private static final int HALF_OPEN_MAX_CALLS = 3; // Allow 3 test calls in HALF_OPEN state

  @Getter
  private final AtomicReference<CircuitState> state = new AtomicReference<>(CircuitState.CLOSED);
  private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
  private final AtomicLong lastFailureTime = new AtomicLong(0);
  private final AtomicInteger halfOpenSuccesses = new AtomicInteger(0);

  /**
   * Check if a request is allowed to proceed.
   * Throws OpenAiCircuitBreakerException if circuit is OPEN.
   */
  public void checkState() {
    CircuitState currentState = state.get();

    if (currentState == CircuitState.OPEN) {
      long timeSinceLastFailure = System.currentTimeMillis() - lastFailureTime.get();

      if (timeSinceLastFailure >= COOLDOWN_PERIOD_MS) {
        log.info("Circuit breaker transitioning from OPEN to HALF_OPEN after cooldown period");
        state.set(CircuitState.HALF_OPEN);
        halfOpenSuccesses.set(0);
      } else {
        long remainingCooldown = (COOLDOWN_PERIOD_MS - timeSinceLastFailure) / 1000;
        throw new OpenAiCircuitBreakerException(
          String.format("Circuit breaker is OPEN. Azure OpenAI service is experiencing issues. " +
            "Retry in %d seconds.", remainingCooldown)
        );
      }
    }

    if (currentState == CircuitState.HALF_OPEN) {
      // In HALF_OPEN state, limit concurrent calls to avoid overwhelming the service
      if (halfOpenSuccesses.get() >= HALF_OPEN_MAX_CALLS) {
        log.info("Half-open test limit reached, blocking further calls until test completes");
        throw new OpenAiCircuitBreakerException(
          "Circuit breaker is HALF_OPEN and testing service recovery. Please retry shortly."
        );
      }
    }
  }

  /**
   * Record a successful API call.
   * Resets failure counter and may close the circuit if in HALF_OPEN state.
   */
  public void recordSuccess() {
    CircuitState currentState = state.get();

    consecutiveFailures.set(0);

    if (currentState == CircuitState.HALF_OPEN) {
      int successes = halfOpenSuccesses.incrementAndGet();
      log.info("Circuit breaker HALF_OPEN: recorded success {}/{}", successes, HALF_OPEN_MAX_CALLS);

      if (successes >= HALF_OPEN_MAX_CALLS) {
        log.info("Circuit breaker transitioning from HALF_OPEN to CLOSED after {} successful test calls",
          HALF_OPEN_MAX_CALLS);
        state.set(CircuitState.CLOSED);
        halfOpenSuccesses.set(0);
      }
    } else if (currentState == CircuitState.OPEN) {
      // Recovery from OPEN state
      log.info("Circuit breaker recorded success while OPEN, transitioning to HALF_OPEN");
      state.set(CircuitState.HALF_OPEN);
      halfOpenSuccesses.set(1);
    }
  }

  /**
   * Record a failed API call (e.g., 429 rate limit, 500 error, timeout).
   * May open the circuit if failure threshold is exceeded.
   */
  public void recordFailure() {
    CircuitState currentState = state.get();

    int failures = consecutiveFailures.incrementAndGet();
    lastFailureTime.set(System.currentTimeMillis());

    log.warn("Circuit breaker recorded failure: {} consecutive failures (threshold: {})",
      failures, FAILURE_THRESHOLD);

    if (currentState == CircuitState.HALF_OPEN) {
      // Failed during recovery test, go back to OPEN
      log.error("Circuit breaker transitioning from HALF_OPEN back to OPEN due to test failure");
      state.set(CircuitState.OPEN);
      halfOpenSuccesses.set(0);
    } else if (currentState == CircuitState.CLOSED && failures >= FAILURE_THRESHOLD) {
      log.error("Circuit breaker transitioning from CLOSED to OPEN after {} consecutive failures", failures);
      state.set(CircuitState.OPEN);
    }
  }

  /**
   * Record a 429 rate limit error.
   * Treated as a temporary failure - increments failure counter but with special logging.
   */
  public void record429RateLimit() {
    log.warn("Circuit breaker: Azure OpenAI rate limit (429) detected");
    recordFailure();
  }

  /**
   * Manually reset the circuit breaker to CLOSED state.
   * Use with caution - typically for administrative purposes.
   */
  public void reset() {
    log.info("Circuit breaker manually reset to CLOSED state");
    state.set(CircuitState.CLOSED);
    consecutiveFailures.set(0);
    halfOpenSuccesses.set(0);
    lastFailureTime.set(0);
  }

  /**
   * Get current circuit breaker metrics.
   */
  public CircuitBreakerMetrics getMetrics() {
    return new CircuitBreakerMetrics(
      state.get(),
      consecutiveFailures.get(),
      lastFailureTime.get() > 0 ? Instant.ofEpochMilli(lastFailureTime.get()) : null,
      halfOpenSuccesses.get()
    );
  }

  public enum CircuitState {
    CLOSED,    // Normal operation
    OPEN,      // Circuit open, rejecting requests
    HALF_OPEN  // Testing recovery
  }

  @Getter
  public static class CircuitBreakerMetrics {
    private final CircuitState state;
    private final int consecutiveFailures;
    private final Instant lastFailureTime;
    private final int halfOpenSuccesses;

    public CircuitBreakerMetrics(CircuitState state, int consecutiveFailures,
                                 Instant lastFailureTime, int halfOpenSuccesses) {
      this.state = state;
      this.consecutiveFailures = consecutiveFailures;
      this.lastFailureTime = lastFailureTime;
      this.halfOpenSuccesses = halfOpenSuccesses;
    }
  }
}
