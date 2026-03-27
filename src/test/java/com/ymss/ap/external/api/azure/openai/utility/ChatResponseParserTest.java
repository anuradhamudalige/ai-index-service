package com.ymss.ap.external.api.azure.openai.utility;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("ChatResponseParser - Unit Tests")
class ChatResponseParserTest {

  private final ChatResponseParser<String> parser = raw -> raw;

  @Test
  @DisplayName("cleanMarkdown returns empty string for null")
  void cleanMarkdown_whenNull_returnsEmpty() {
    assertEquals("", parser.cleanMarkdown(null));
  }

  @Test
  @DisplayName("cleanMarkdown removes markdown fences")
  void cleanMarkdown_removesCodeFences() {
    String result = parser.cleanMarkdown("```json\n{\"a\":1}\n```");

    assertEquals("{\"a\":1}", result);
  }

  @Test
  @DisplayName("cleanMarkdown extracts first json from explanatory text")
  void cleanMarkdown_extractsJsonFromText() {
    String result = parser.cleanMarkdown("Here is your output: [{\"a\":1}]");

    assertEquals("[{\"a\":1}]", result);
  }
}

