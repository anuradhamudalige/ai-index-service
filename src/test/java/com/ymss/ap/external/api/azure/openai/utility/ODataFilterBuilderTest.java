package com.ymss.ap.external.api.azure.openai.utility;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ODataFilterBuilder - Unit Tests")
class ODataFilterBuilderTest {

  @Test
  @DisplayName("buildFilter returns null when filters are null or empty")
  void buildFilter_whenNullOrEmpty_returnsNull() {
    assertNull(ODataFilterBuilder.buildFilter(null, SampleModel.class));
    assertNull(ODataFilterBuilder.buildFilter(Map.of(), SampleModel.class));
  }

  @Test
  @DisplayName("buildFilter handles string escaping numeric and boolean values")
  void buildFilter_formatsValuesCorrectly() {
    Map<String, Map<String, Object>> filters = new LinkedHashMap<>();
    filters.put("name", Map.of("eq", "O'Reilly"));
    filters.put("count", Map.of("gt", 3));
    filters.put("active", Map.of("eq", true));

    String filter = ODataFilterBuilder.buildFilter(filters, SampleModel.class);

    assertEquals("displayName eq 'O''Reilly' and count gt 3 and active eq true", filter);
  }

  @Test
  @DisplayName("buildFilter supports in operator")
  void buildFilter_withInOperator_buildsSearchInExpression() {
    Map<String, Map<String, Object>> filters = Map.of(
      "name", Map.of("in", List.of("A", "B"))
    );

    String filter = ODataFilterBuilder.buildFilter(filters, SampleModel.class);

    assertEquals("search.in(displayName, 'A,B', ',')", filter);
  }

  @Test
  @DisplayName("buildFilter throws on unsupported operator")
  void buildFilter_withUnsupportedOperator_throws() {
    Map<String, Map<String, Object>> filters = Map.of(
      "name", Map.of("contains", "x")
    );

    assertThrows(IllegalArgumentException.class,
      () -> ODataFilterBuilder.buildFilter(filters, SampleModel.class));
  }

  @Test
  @DisplayName("and and or join expressions")
  void andOr_joinExpressions() {
    assertEquals("a and b", ODataFilterBuilder.and(List.of("a", "b")));
    assertEquals("x or y", ODataFilterBuilder.or(List.of("x", "y")));
    assertNull(ODataFilterBuilder.and(List.of()));
    assertNull(ODataFilterBuilder.or(null));
  }

  private static class SampleModel {
    @JsonProperty("displayName")
    private String name;
    private Integer count;
    private Boolean active;
  }
}

