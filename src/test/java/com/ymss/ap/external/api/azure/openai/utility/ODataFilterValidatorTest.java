package com.ymss.ap.external.api.azure.openai.utility;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ODataFilterValidator - Unit Tests")
class ODataFilterValidatorTest {

  @Test
  @DisplayName("validateFilter returns true for valid field and operator")
  void validateFilter_withValidInput_returnsTrue() {
    Map<String, Map<String, Object>> filters = Map.of("name", Map.of("eq", "john"));

    assertTrue(ODataFilterValidator.validateFilter(filters, SampleModel.class));
  }

  @Test
  @DisplayName("validateFilter throws for unknown field")
  void validateFilter_withInvalidField_throws() {
    Map<String, Map<String, Object>> filters = Map.of("unknown", Map.of("eq", "john"));

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
      () -> ODataFilterValidator.validateFilter(filters, SampleModel.class));

    assertTrue(ex.getMessage().contains("Invalid field"));
  }

  @Test
  @DisplayName("validateFilter throws for invalid operator")
  void validateFilter_withInvalidOperator_throws() {
    Map<String, Map<String, Object>> filters = Map.of("name", Map.of("contains", "john"));

    IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
      () -> ODataFilterValidator.validateFilter(filters, SampleModel.class));

    assertTrue(ex.getMessage().contains("Invalid operator"));
  }

  @Test
  @DisplayName("getJsonPropertyName returns annotation value when present")
  void getJsonPropertyName_returnsAnnotationValue() {
    assertEquals("displayName", ODataFilterValidator.getJsonPropertyName("name", SampleModel.class));
    assertEquals("age", ODataFilterValidator.getJsonPropertyName("age", SampleModel.class));
  }

  @Test
  @DisplayName("getJsonPropertyName throws when field missing")
  void getJsonPropertyName_whenMissing_throws() {
    assertThrows(IllegalArgumentException.class,
      () -> ODataFilterValidator.getJsonPropertyName("missing", SampleModel.class));
  }

  private static class SampleModel {
    @JsonProperty("displayName")
    private String name;
    private Integer age;
  }
}

