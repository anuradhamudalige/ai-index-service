package com.ymss.ap.external.api.azure.openai.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Wraps the parsed AI response with metadata about token usage and completion status.
 * Used to detect truncation and monitor token consumption.
 *
 * @param <T> the type of the parsed response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatCompletionResult<T> {
  /**
   * The parsed response from the AI model.
   */
  private T parsedResult;

  /**
   * Total number of tokens used (prompt + completion).
   */
  private Integer totalTokens;

  /**
   * Number of tokens in the prompt.
   */
  private Integer promptTokens;

  /**
   * Number of tokens in the completion (response).
   */
  private Integer completionTokens;

  /**
   * The reason the completion finished.
   * Possible values: "stop" (natural completion), "length" (truncated due to token limit),
   * "content_filter" (content filtered), null (error or not available).
   */
  private String finishReason;

  /**
   * Check if the response was truncated due to token limit.
   *
   * @return true if finish reason is "length"
   */
  public boolean isTruncated() {
    return "length".equalsIgnoreCase(finishReason);
  }

  /**
   * Check if the response completed naturally.
   *
   * @return true if finish reason is "stop"
   */
  public boolean isComplete() {
    return "stop".equalsIgnoreCase(finishReason);
  }
}
