package com.ymss.ap.application.files.service;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.ymss.ap.external.api.azure.openai.utility.ChatResponseParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Parser for extracting a single detailed field (columns, referencedColumns, sqlText, or referencedObjects)
 * for all statements in a SQL file. Returns a map of entityName -> field value.
 * Used in phase 2 of chunked parsing.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DetailedFieldParser implements ChatResponseParser<Map<String, JsonElement>> {

  private final Gson gson;

  @Override
  public Map<String, JsonElement> parse(String rawResponse) {
    try {
      // Clean markdown if present
      String cleaned = cleanMarkdown(rawResponse);

      if (cleaned == null || cleaned.trim().isEmpty()) {
        log.warn("Empty response from AI for detailed field, returning empty map");
        return new HashMap<>();
      }

      JsonElement root = gson.fromJson(cleaned, JsonElement.class);

      if (root.isJsonObject()) {
        return parseFromObject(root.getAsJsonObject());
      } else if (root.isJsonNull()) {
        log.warn("Null JSON response from AI for detailed field, returning empty map");
        return new HashMap<>();
      }

      throw new IllegalArgumentException("Unexpected JSON structure for detailed field: expected object, got " + root.getClass().getSimpleName());
    } catch (JsonSyntaxException e) {
      log.error("Failed to parse detailed field JSON response: {}", rawResponse, e);
      throw new RuntimeException("Invalid JSON response from AI for detailed field", e);
    }
  }

  /**
   * Parse JSON object as map of entityName -> field value.
   * Expected format: {"entityName1": <value>, "entityName2": <value>, ...}
   * Where <value> can be a string, array, or object depending on the field type.
   */
  private Map<String, JsonElement> parseFromObject(JsonObject jsonObject) {
    try {
      Map<String, JsonElement> result = new HashMap<>();

      for (Map.Entry<String, JsonElement> entry : jsonObject.entrySet()) {
        String entityName = entry.getKey();
        JsonElement value = entry.getValue();
        result.put(entityName, value);
      }

      log.debug("Successfully parsed detailed field map with {} entries", result.size());
      return result;
    } catch (Exception e) {
      log.error("Failed to parse JSON object into field map: {}", jsonObject, e);
      throw new RuntimeException("Failed to parse detailed field from object", e);
    }
  }
}
