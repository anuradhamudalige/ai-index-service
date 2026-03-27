package com.ymss.ap.application.files.service;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DetailedFieldParser - Unit Tests")
class DetailedFieldParserTest {

  private final DetailedFieldParser parser = new DetailedFieldParser(new Gson());

  @Test
  @DisplayName("parse returns map for valid object response")
  void parse_withValidObject_returnsMap() {
    String raw = "```json\n{\"EMP\":[\"ID\",\"NAME\"],\"DEPT\":\"D1\"}\n```";

    Map<String, JsonElement> result = parser.parse(raw);

    assertEquals(2, result.size());
    assertTrue(result.containsKey("EMP"));
    assertTrue(result.get("EMP").isJsonArray());
    assertEquals("D1", result.get("DEPT").getAsString());
  }

  @Test
  @DisplayName("parse returns empty map for empty response")
  void parse_withEmptyResponse_returnsEmptyMap() {
    Map<String, JsonElement> result = parser.parse("   ");

    assertTrue(result.isEmpty());
  }

  @Test
  @DisplayName("parse returns empty map for null json")
  void parse_withJsonNull_returnsEmptyMap() {
    Map<String, JsonElement> result = parser.parse("null");

    assertTrue(result.isEmpty());
  }

  @Test
  @DisplayName("parse throws for unexpected non-object response")
  void parse_withArray_throws() {
    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> parser.parse("[1,2]"));

    assertTrue(ex.getMessage().contains("Unexpected JSON structure"));
  }

  @Test
  @DisplayName("parse wraps json syntax error")
  void parse_withInvalidJson_throwsRuntimeException() {
    RuntimeException ex = assertThrows(RuntimeException.class, () -> parser.parse("{invalid"));

    assertTrue(ex.getMessage().contains("Invalid JSON response"));
  }
}

