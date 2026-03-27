package com.ymss.ap.external.api.azure.openai;

import com.ymss.ap.external.api.azure.openai.exception.OpenAiCircuitBreakerException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OpenAiCircuitBreaker - Unit Tests")
class OpenAiCircuitBreakerTest {

  @Test
  @DisplayName("recordFailure opens circuit after threshold")
  void recordFailure_opensAfterThreshold() {
    OpenAiCircuitBreaker breaker = new OpenAiCircuitBreaker();

    for (int i = 0; i < 10; i++) {
      breaker.recordFailure();
    }

    assertEquals(OpenAiCircuitBreaker.CircuitState.OPEN, breaker.getState().get());
    OpenAiCircuitBreaker.CircuitBreakerMetrics metrics = breaker.getMetrics();
    assertEquals(10, metrics.getConsecutiveFailures());
    assertNotNull(metrics.getLastFailureTime());
  }

  @Test
  @DisplayName("checkState throws while open and cooldown not elapsed")
  void checkState_whenOpenBeforeCooldown_throws() {
    OpenAiCircuitBreaker breaker = new OpenAiCircuitBreaker();
    for (int i = 0; i < 10; i++) {
      breaker.recordFailure();
    }

    OpenAiCircuitBreakerException ex = assertThrows(OpenAiCircuitBreakerException.class, breaker::checkState);
    assertTrue(ex.getMessage().contains("OPEN"));
  }

  @Test
  @DisplayName("half-open closes after required successful probes")
  void recordSuccess_inHalfOpen_closesAfterThree() {
    OpenAiCircuitBreaker breaker = new OpenAiCircuitBreaker();

    breaker.getState().set(OpenAiCircuitBreaker.CircuitState.HALF_OPEN);
    breaker.recordSuccess();
    breaker.recordSuccess();
    assertEquals(OpenAiCircuitBreaker.CircuitState.HALF_OPEN, breaker.getState().get());

    breaker.recordSuccess();
    assertEquals(OpenAiCircuitBreaker.CircuitState.CLOSED, breaker.getState().get());
    assertEquals(0, breaker.getMetrics().getHalfOpenSuccesses());
  }

  @Test
  @DisplayName("failure during half-open reopens circuit")
  void recordFailure_inHalfOpen_reopensCircuit() {
    OpenAiCircuitBreaker breaker = new OpenAiCircuitBreaker();
    breaker.getState().set(OpenAiCircuitBreaker.CircuitState.HALF_OPEN);

    breaker.recordFailure();

    assertEquals(OpenAiCircuitBreaker.CircuitState.OPEN, breaker.getState().get());
  }

  @Test
  @DisplayName("reset clears state and metrics")
  void reset_restoresDefaults() {
    OpenAiCircuitBreaker breaker = new OpenAiCircuitBreaker();
    breaker.recordFailure();
    breaker.getState().set(OpenAiCircuitBreaker.CircuitState.HALF_OPEN);
    breaker.recordSuccess();

    breaker.reset();

    OpenAiCircuitBreaker.CircuitBreakerMetrics metrics = breaker.getMetrics();
    assertEquals(OpenAiCircuitBreaker.CircuitState.CLOSED, metrics.getState());
    assertEquals(0, metrics.getConsecutiveFailures());
    assertEquals(0, metrics.getHalfOpenSuccesses());
    assertNull(metrics.getLastFailureTime());
  }

  @Test
  @DisplayName("metrics expose timestamp when last failure exists")
  void getMetrics_exposesFailureTimestamp() {
    OpenAiCircuitBreaker breaker = new OpenAiCircuitBreaker();
    breaker.recordFailure();

    Instant lastFailureTime = breaker.getMetrics().getLastFailureTime();

    assertNotNull(lastFailureTime);
    assertTrue(lastFailureTime.isBefore(Instant.now().plusSeconds(1)));
  }
}

