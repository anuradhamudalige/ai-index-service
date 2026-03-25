package com.ymss.ap.external.exceptions;

import lombok.Getter;

/**
 * Exception thrown when Azure OpenAI filters content due to content management policy.
 * This includes jailbreak detection, hate speech, violence, sexual content, etc.
 * These errors should not be retried with the same content - sanitization is required first.
 */
@Getter
public class ContentFilterException extends RuntimeException {

  private final String errorCode;
  private final String filterType;

  public ContentFilterException(String message, String errorCode, String filterType) {
    super(message);
    this.errorCode = errorCode;
    this.filterType = filterType;
  }

  @Override
  public String getMessage() {
    return String.format("%s (Code: %s, Filter: %s)",
      super.getMessage(), errorCode, filterType);
  }
}
