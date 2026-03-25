package com.ymss.ap.external.api.azure.openai.exception;

/**
 * Exception thrown when Azure OpenAI API call times out.
 * This typically indicates the request took too long (e.g., processing a very large file).
 * Should not be retried - instead, should trigger fallback strategies like chunked parsing.
 */
public class OpenAiTimeoutException extends RuntimeException {

  private final long timeoutSeconds;

  public OpenAiTimeoutException(String message, long timeoutSeconds, Throwable cause) {
    super(message, cause);
    this.timeoutSeconds = timeoutSeconds;
  }

  public long getTimeoutSeconds() {
    return timeoutSeconds;
  }
}
