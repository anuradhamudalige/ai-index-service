package com.ymss.ap.external.api.azure.openai.exception;

/**
 * Exception thrown when the OpenAI circuit breaker is open.
 * Indicates that the Azure OpenAI service is experiencing issues and requests are being rejected.
 */
public class OpenAiCircuitBreakerException extends RuntimeException {

  public OpenAiCircuitBreakerException(String message) {
    super(message);
  }

  public OpenAiCircuitBreakerException(String message, Throwable cause) {
    super(message, cause);
  }
}
