package com.ymss.ap.application.files.service;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import com.ymss.ap.application.files.model.SqlStatementInfo;
import com.ymss.ap.external.api.azure.openai.utility.ChatResponseParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class SqlMetaDataChatResponseParser implements ChatResponseParser<List<SqlStatementInfo>> {

  private final Gson gson;

  @Override
  public List<SqlStatementInfo> parse(String rawResponse) {
    try {
      // Clean markdown if present
      String cleaned = cleanMarkdown(rawResponse);

      if (cleaned == null || cleaned.trim().isEmpty()) {
        log.warn("Empty response from AI, returning empty list");
        return Collections.emptyList();
      }

      JsonElement root = gson.fromJson(cleaned, JsonElement.class);

      if (root.isJsonArray()) {
        return parseFromArray(root.getAsJsonArray());
      } else if (root.isJsonObject()) {
        return parseFromObject(root.getAsJsonObject());
      } else if (root.isJsonNull()) {
        log.warn("Null JSON response from AI, returning empty list");
        return Collections.emptyList();
      }

      throw new IllegalArgumentException("Unexpected JSON structure: expected array or object, got " + root.getClass().getSimpleName());
    } catch (JsonSyntaxException e) {
      log.error("Failed to parse JSON response: {}", rawResponse, e);
      throw new RuntimeException("Invalid JSON response from AI", e);
    }
  }

  /**
   * Parse JSON array directly into List<SqlStatementInfo>
   */
  private List<SqlStatementInfo> parseFromArray(JsonArray jsonArray) {
    try {
      Type listType = new TypeToken<ArrayList<SqlStatementInfo>>() {
      }.getType();
      List<SqlStatementInfo> result = gson.fromJson(jsonArray, listType);

      if (result == null) {
        log.warn("Gson returned null when parsing array, returning empty list");
        return Collections.emptyList();
      }

      log.debug("Successfully parsed {} SqlStatementInfo objects from array", result.size());
      return result;
    } catch (Exception e) {
      log.error("Failed to parse JSON array into List<SqlStatementInfo>: {}", jsonArray, e);
      throw new RuntimeException("Failed to parse SQL metadata from array", e);
    }
  }

  /**
   * Handle case where AI returns an object wrapper around the array.
   * Common patterns:
   * - {"statements": [...]}
   * - {"data": [...]}
   * - {"results": [...]}
   * Or a single statement object that should be wrapped in a list.
   */
  private List<SqlStatementInfo> parseFromObject(JsonObject jsonObject) {
    try {
      // Check common wrapper keys
      String[] possibleKeys = {"statements", "data", "results", "items", "sqlStatements"};

      for (String key : possibleKeys) {
        if (jsonObject.has(key) && jsonObject.get(key).isJsonArray()) {
          log.debug("Found array under key '{}', parsing as array", key);
          return parseFromArray(jsonObject.get(key).getAsJsonArray());
        }
      }

      // If no wrapper found, assume the object itself is a single SqlStatementInfo
      log.debug("Treating object as single SqlStatementInfo");
      SqlStatementInfo singleStatement = gson.fromJson(jsonObject, SqlStatementInfo.class);

      if (singleStatement == null) {
        log.warn("Gson returned null when parsing single object, returning empty list");
        return Collections.emptyList();
      }

      return Collections.singletonList(singleStatement);
    } catch (Exception e) {
      log.error("Failed to parse JSON object into List<SqlStatementInfo>: {}", jsonObject, e);
      throw new RuntimeException("Failed to parse SQL metadata from object", e);
    }
  }
}
