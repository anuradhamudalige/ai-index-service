package com.ymss.ap.external.api.azure.openai.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("ChatCompletionResult - Unit Tests")
class ChatCompletionResultTest {

  @Test
  @DisplayName("isTruncated and isComplete derive from finishReason")
  void statusHelpers_useFinishReason() {
    ChatCompletionResult<String> truncated = ChatCompletionResult.<String>builder().finishReason("length").build();
    ChatCompletionResult<String> complete = ChatCompletionResult.<String>builder().finishReason("stop").build();
    ChatCompletionResult<String> unknown = ChatCompletionResult.<String>builder().finishReason("other").build();

    assertTrue(truncated.isTruncated());
    assertFalse(truncated.isComplete());

    assertTrue(complete.isComplete());
    assertFalse(complete.isTruncated());

    assertFalse(unknown.isComplete());
    assertFalse(unknown.isTruncated());
  }
}

