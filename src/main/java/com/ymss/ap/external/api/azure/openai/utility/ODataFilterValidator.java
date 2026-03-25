package com.ymss.ap.external.api.azure.openai.utility;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.experimental.UtilityClass;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;

@UtilityClass
public class ODataFilterValidator {

  private static final Set<String> VALID_OPERATORS = Set.of(
    "eq", "ne", "gt", "lt", "ge", "le",
    "and", "or", "not",
    "any", "all",
    "in", "search.in", "search.ismatch", "search.ismatchscoring",
    "geo.distance", "geo.intersects"
  );

  public static boolean validateFilter(Map<String, Map<String, Object>> filters, Class<?> modelClass) {
    for (Map.Entry<String, Map<String, Object>> entry : filters.entrySet()) {
      String field = entry.getKey();

      if (!fieldExistsInModel(field, modelClass)) {
        throw new IllegalArgumentException("Invalid field: " + field);
      }

      for (String operator : entry.getValue().keySet()) {
        if (!VALID_OPERATORS.contains(operator.toLowerCase())) {
          throw new IllegalArgumentException("Invalid operator: " + operator);
        }
      }
    }
    return true;
  }

  /**
   * Checks if a field exists in the model class by field name.
   *
   * @param fieldName  The field name to check
   * @param modelClass The model class
   * @return true if the field exists, false otherwise
   */
  private static boolean fieldExistsInModel(String fieldName, Class<?> modelClass) {
    for (Field field : modelClass.getDeclaredFields()) {
      if (field.getName().equals(fieldName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Gets the JsonProperty value for a field, or the field name if JsonProperty is not defined.
   *
   * @param fieldName  The field name
   * @param modelClass The model class
   * @return The JsonProperty value or field name
   */
  public static String getJsonPropertyName(String fieldName, Class<?> modelClass) {
    for (Field field : modelClass.getDeclaredFields()) {
      if (field.getName().equals(fieldName)) {
        JsonProperty annotation = field.getAnnotation(JsonProperty.class);
        if (annotation != null && annotation.value() != null && !annotation.value().isEmpty()) {
          return annotation.value();
        }
        return fieldName;
      }
    }
    throw new IllegalArgumentException("Field not found: " + fieldName);
  }
}

