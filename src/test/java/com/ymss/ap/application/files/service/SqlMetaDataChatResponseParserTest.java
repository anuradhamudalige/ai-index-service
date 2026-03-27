package com.ymss.ap.application.files.service;

import com.google.gson.Gson;
import com.ymss.ap.application.files.model.SqlStatementInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SqlMetaDataChatResponseParser - Unit Tests")
class SqlMetaDataChatResponseParserTest {

  private final SqlMetaDataChatResponseParser parser = new SqlMetaDataChatResponseParser(new Gson());

  @Test
  @DisplayName("parse handles array response")
  void parse_withArray_returnsList() {
    String raw = "[{\"entityType\":\"TABLE\",\"entityName\":\"EMP\",\"operation\":\"SELECT\"}]";

    List<SqlStatementInfo> result = parser.parse(raw);

    assertEquals(1, result.size());
    assertEquals("EMP", result.getFirst().getEntityName());
  }

  @Test
  @DisplayName("parse handles wrapped object response")
  void parse_withWrapperObject_returnsList() {
    String raw = "{\"results\":[{\"entityType\":\"TABLE\",\"entityName\":\"DEPT\",\"operation\":\"INSERT\"}]}";

    List<SqlStatementInfo> result = parser.parse(raw);

    assertEquals(1, result.size());
    assertEquals("DEPT", result.getFirst().getEntityName());
  }

  @Test
  @DisplayName("parse handles single statement object")
  void parse_withSingleObject_wrapsInList() {
    String raw = "{\"entityName\":\"BONUS\",\"operation\":\"DELETE\"}";

    List<SqlStatementInfo> result = parser.parse(raw);

    assertEquals(1, result.size());
    assertEquals("BONUS", result.getFirst().getEntityName());
  }

  @Test
  @DisplayName("parse returns empty list for empty input")
  void parse_withEmptyInput_returnsEmptyList() {
    assertTrue(parser.parse(" ").isEmpty());
  }

  @Test
  @DisplayName("parse returns empty list for null json")
  void parse_withJsonNull_returnsEmptyList() {
    assertTrue(parser.parse("null").isEmpty());
  }

  @Test
  @DisplayName("parse throws for invalid json")
  void parse_withInvalidJson_throwsRuntimeException() {
    RuntimeException ex = assertThrows(RuntimeException.class, () -> parser.parse("{bad"));

    assertTrue(ex.getMessage().contains("Invalid JSON response"));
  }
}

