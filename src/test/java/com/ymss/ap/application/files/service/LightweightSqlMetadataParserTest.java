package com.ymss.ap.application.files.service;

import com.google.gson.Gson;
import com.ymss.ap.application.files.model.LightweightSqlMetadata;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("LightweightSqlMetadataParser - Unit Tests")
class LightweightSqlMetadataParserTest {

  private final LightweightSqlMetadataParser parser = new LightweightSqlMetadataParser(new Gson());

  @Test
  @DisplayName("parse handles json array")
  void parse_withArray_returnsList() {
    String raw = "[{\"entityType\":\"TABLE\",\"entityName\":\"EMP\",\"operation\":\"SELECT\"}]";

    List<LightweightSqlMetadata> result = parser.parse(raw);

    assertEquals(1, result.size());
    assertEquals("EMP", result.getFirst().getEntityName());
  }

  @Test
  @DisplayName("parse handles wrapped array object")
  void parse_withWrapperObject_returnsList() {
    String raw = "{\"statements\":[{\"entityName\":\"DEPT\",\"operation\":\"INSERT\"}]}";

    List<LightweightSqlMetadata> result = parser.parse(raw);

    assertEquals(1, result.size());
    assertEquals("DEPT", result.getFirst().getEntityName());
  }

  @Test
  @DisplayName("parse handles single object by wrapping it")
  void parse_withSingleObject_wrapsAsList() {
    String raw = "{\"entityType\":\"TABLE\",\"entityName\":\"BONUS\",\"operation\":\"DELETE\"}";

    List<LightweightSqlMetadata> result = parser.parse(raw);

    assertEquals(1, result.size());
    assertEquals("BONUS", result.getFirst().getEntityName());
  }

  @Test
  @DisplayName("parse returns empty list for empty input")
  void parse_withEmptyInput_returnsEmptyList() {
    List<LightweightSqlMetadata> result = parser.parse("  ");

    assertTrue(result.isEmpty());
  }

  @Test
  @DisplayName("parse returns empty list for json null")
  void parse_withJsonNull_returnsEmptyList() {
    List<LightweightSqlMetadata> result = parser.parse("null");

    assertTrue(result.isEmpty());
  }

  @Test
  @DisplayName("parse throws for invalid json")
  void parse_withInvalidJson_throwsRuntimeException() {
    RuntimeException ex = assertThrows(RuntimeException.class, () -> parser.parse("{bad"));

    assertTrue(ex.getMessage().contains("Invalid JSON response"));
  }
}

