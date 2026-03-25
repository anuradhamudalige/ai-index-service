package com.ymss.ap.external.api.azure.openai.utility;

/**
 * Utility class for parsing AI chat responses.
 * Contains the ResponseParser interface and legacy backward-compatible methods.
 */
public interface ChatResponseParser<T> {
  /**
   * Functional interface for parsing raw AI responses into desired types.
   *
   * @param rawResponse the raw response string from the AI model
   * @return parsed object of type T
   */
  T parse(String rawResponse);

  /**
   * Utility method to clean markdown code blocks from AI responses.
   * Removes ```json and ``` markers that AI models often include.
   * Also extracts JSON from responses that include explanatory text.
   * Can be used by ResponseParser implementations.
   *
   * @param response the raw response
   * @return cleaned response containing only JSON
   */
  default String cleanMarkdown(String response) {
    if (response == null) {
      return "";
    }
    String cleaned = response.trim();

    // Remove markdown code blocks
    if (cleaned.startsWith("```json")) {
      cleaned = cleaned.substring(7);
    }
    if (cleaned.startsWith("```")) {
      cleaned = cleaned.substring(3);
    }
    if (cleaned.endsWith("```")) {
      cleaned = cleaned.substring(0, cleaned.length() - 3);
    }
    cleaned = cleaned.trim();

    // Extract JSON from text that includes explanations
    // Find the first JSON structure (array or object)
    int arrayStart = cleaned.indexOf('[');
    int objectStart = cleaned.indexOf('{');

    int jsonStart = -1;
    if (arrayStart != -1 && objectStart != -1) {
      jsonStart = Math.min(arrayStart, objectStart);
    } else if (arrayStart != -1) {
      jsonStart = arrayStart;
    } else if (objectStart != -1) {
      jsonStart = objectStart;
    }

    if (jsonStart > 0) {
      // There's text before the JSON, extract from JSON start
      cleaned = cleaned.substring(jsonStart).trim();
    }

    return cleaned;
  }

}


