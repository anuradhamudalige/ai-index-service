package com.ymss.ap.application.files.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Lightweight SQL metadata containing only essential fields.
 * Used in phase 1 of chunked parsing to minimize token usage.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LightweightSqlMetadata {
  private String entityType;
  private String entityName;
  private String operation;
  private String schema;
  private Boolean usesCursor;
  private Boolean usesDynamicSql;
  private String parseConfidence;
}
