package com.ymss.ap.application.files.service;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import com.ymss.ap.application.files.model.LightweightSqlMetadata;
import com.ymss.ap.external.api.azure.openai.utility.ChatResponseParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Parser for lightweight SQL metadata containing only essential fields.
 * Used in phase 1 of chunked parsing to extract basic statement information
 * with minimal token usage.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class LightweightSqlMetadataParser implements ChatResponseParser<List<LightweightSqlMetadata>> {

  private final Gson gson;

  @Override
  public List<LightweightSqlMetadata> parse(String rawResponse) {
    try {
      // Clean markdown if present
      String cleaned = cleanMarkdown(rawResponse);

      if (cleaned == null || cleaned.trim().isEmpty()) {
        log.warn("Empty response from AI for lightweight metadata, returning empty list");
        return Collections.emptyList();
      }

      log.debug("Cleaned response for parsing: {}", cleaned.substring(0, Math.min(200, cleaned.length())));

      JsonElement root = gson.fromJson(cleaned, JsonElement.class);

      if (root.isJsonArray()) {
        return parseFromArray(root.getAsJsonArray());
      } else if (root.isJsonObject()) {
        return parseFromObject(root.getAsJsonObject());
      } else if (root.isJsonNull()) {
        log.warn("Null JSON response from AI for lightweight metadata, returning empty list");
        return Collections.emptyList();
      }

      throw new IllegalArgumentException("Unexpected JSON structure: expected array or object, got " + root.getClass().getSimpleName());
    } catch (JsonSyntaxException e) {
      log.error("Failed to parse lightweight metadata JSON response. Raw response (first 500 chars): {}",
        rawResponse != null ? rawResponse.substring(0, Math.min(500, rawResponse.length())) : "null", e);
      throw new RuntimeException("Invalid JSON response from AI for lightweight metadata", e);
    }
  }

  /**
   * Parse JSON array directly into List<LightweightSqlMetadata>
   */
  private List<LightweightSqlMetadata> parseFromArray(JsonArray jsonArray) {
    try {
      Type listType = new TypeToken<ArrayList<LightweightSqlMetadata>>() {
      }.getType();
      List<LightweightSqlMetadata> result = gson.fromJson(jsonArray, listType);

      if (result == null) {
        log.warn("Gson returned null when parsing lightweight metadata array, returning empty list");
        return Collections.emptyList();
      }

      log.debug("Successfully parsed {} lightweight metadata objects from array", result.size());
      return result;
    } catch (Exception e) {
      log.error("Failed to parse JSON array into List<LightweightSqlMetadata>: {}", jsonArray, e);
      throw new RuntimeException("Failed to parse lightweight metadata from array", e);
    }
  }

  /**
   * Handle case where AI returns an object wrapper around the array.
   * Common patterns:
   * - {"statements": [...]}
   * - {"data": [...]}
   * - {"results": [...]}
   */
  private List<LightweightSqlMetadata> parseFromObject(JsonObject jsonObject) {
    try {
      // Check common wrapper keys
      String[] possibleKeys = {"statements", "data", "results", "items", "sqlStatements", "metadata"};

      for (String key : possibleKeys) {
        if (jsonObject.has(key) && jsonObject.get(key).isJsonArray()) {
          log.debug("Found array under key '{}', parsing as array", key);
          return parseFromArray(jsonObject.get(key).getAsJsonArray());
        }
      }

      // If no wrapper found, assume the object itself is a single LightweightSqlMetadata
      log.debug("Treating object as single LightweightSqlMetadata");
      LightweightSqlMetadata singleStatement = gson.fromJson(jsonObject, LightweightSqlMetadata.class);

      if (singleStatement == null) {
        log.warn("Gson returned null when parsing single lightweight metadata object, returning empty list");
        return Collections.emptyList();
      }

      return Collections.singletonList(singleStatement);
    } catch (Exception e) {
      log.error("Failed to parse JSON object into List<LightweightSqlMetadata>: {}", jsonObject, e);
      throw new RuntimeException("Failed to parse lightweight metadata from object", e);
    }
  }
}
