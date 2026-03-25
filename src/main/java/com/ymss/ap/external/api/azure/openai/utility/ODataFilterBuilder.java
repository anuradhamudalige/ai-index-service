package com.ymss.ap.external.api.azure.openai.utility;

import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Builder for constructing OData filter expressions compatible with Azure Cognitive Search.
 * Supports standard OData operators: eq, ne, gt, lt, ge, le, and, or, not, etc.
 */
@Slf4j
@UtilityClass
public class ODataFilterBuilder {

  private static final String AND_OPERATOR = " and ";
  private static final String OR_OPERATOR = " or ";

  /**
   * Builds an OData filter string from a map of filters with nested operator maps.
   * <p>
   * Example input:
   * {
   * "company": { "eq": "ABC" },
   * "status": { "eq": "active" }
   * }
   * <p>
   * Example output: "company eq 'ABC' and status eq 'active'"
   *
   * @param filters    Map of field names to operator-value maps
   * @param modelClass The model class to validate field names against
   * @return OData filter string, or null if filters are empty
   */
  public static String buildFilter(Map<String, Map<String, Object>> filters, Class<?> modelClass) {
    if (filters == null || filters.isEmpty()) {
      return null;
    }

    // Validate filters against model class
    ODataFilterValidator.validateFilter(filters, modelClass);

    List<String> filterExpressions = new ArrayList<>();

    for (Map.Entry<String, Map<String, Object>> entry : filters.entrySet()) {
      String fieldName = entry.getKey();
      // Get the JsonProperty value or field name
      String jsonPropertyName = ODataFilterValidator.getJsonPropertyName(fieldName, modelClass);
      Map<String, Object> operators = entry.getValue();

      for (Map.Entry<String, Object> operatorEntry : operators.entrySet()) {
        String operator = operatorEntry.getKey();
        Object value = operatorEntry.getValue();

        String expression = buildSingleExpression(jsonPropertyName, operator, value);
        filterExpressions.add(expression);
      }
    }

    String result = String.join(AND_OPERATOR, filterExpressions);
    log.debug("Built OData filter: {}", result);
    return result;
  }

  /**
   * Builds a single filter expression for a field, operator, and value.
   *
   * @param fieldName The field name
   * @param operator  The operator (eq, ne, gt, lt, ge, le, etc.)
   * @param value     The value to compare against
   * @return The filter expression string
   */
  private static String buildSingleExpression(String fieldName, String operator, Object value) {
    String formattedValue = formatValue(value);

    return switch (operator.toLowerCase()) {
      case "eq" -> String.format("%s eq %s", fieldName, formattedValue);
      case "ne" -> String.format("%s ne %s", fieldName, formattedValue);
      case "gt" -> String.format("%s gt %s", fieldName, formattedValue);
      case "lt" -> String.format("%s lt %s", fieldName, formattedValue);
      case "ge" -> String.format("%s ge %s", fieldName, formattedValue);
      case "le" -> String.format("%s le %s", fieldName, formattedValue);
      case "in" -> buildInExpression(fieldName, value);
      default -> throw new IllegalArgumentException("Unsupported operator: " + operator);
    };
  }

  /**
   * Builds an 'in' expression for a field and list of values.
   * Example: "type in ('pdf', 'doc')" becomes "search.in(type, 'pdf,doc', ',')"
   *
   * @param fieldName The field name
   * @param value     The list of values
   * @return The 'in' filter expression
   */
  private static String buildInExpression(String fieldName, Object value) {
    if (value instanceof List<?> list) {
      String values = list.stream()
        .map(ODataFilterBuilder::formatValueForIn)
        .collect(Collectors.joining(","));
      return String.format("search.in(%s, '%s', ',')", fieldName, values);
    }
    throw new IllegalArgumentException("'in' operator requires a list of values");
  }

  /**
   * Formats a value for use in an OData filter expression.
   * Strings are wrapped in single quotes, numbers and booleans are used as-is.
   *
   * @param value The value to format
   * @return The formatted value string
   */
  private static String formatValue(Object value) {
    if (value == null) {
      return "null";
    }
    if (value instanceof String) {
      // Escape single quotes in the string value
      String escaped = value.toString().replace("'", "''");
      return String.format("'%s'", escaped);
    }
    if (value instanceof Number || value instanceof Boolean) {
      return value.toString();
    }
    // For other types, treat as string
    String escaped = value.toString().replace("'", "''");
    return String.format("'%s'", escaped);
  }

  /**
   * Formats a value for use in an 'in' expression (without quotes).
   *
   * @param value The value to format
   * @return The formatted value string
   */
  private static String formatValueForIn(Object value) {
    if (value instanceof String) {
      return value.toString().replace("'", "''");
    }
    return value.toString();
  }

  /**
   * Combines multiple filter expressions with AND operator.
   *
   * @param expressions List of filter expressions
   * @return Combined filter string
   */
  public static String and(List<String> expressions) {
    if (expressions == null || expressions.isEmpty()) {
      return null;
    }
    return String.join(AND_OPERATOR, expressions);
  }

  /**
   * Combines multiple filter expressions with OR operator.
   *
   * @param expressions List of filter expressions
   * @return Combined filter string
   */
  public static String or(List<String> expressions) {
    if (expressions == null || expressions.isEmpty()) {
      return null;
    }
    return String.join(OR_OPERATOR, expressions);
  }
}

