package com.ymss.ap.application.files.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashSet;

/**
 * Holds parsed SQL statement details for extraction.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SqlStatementInfo {
  private String entityType;
  private String entityName;
  private String operation;
  private String schema;
  private HashSet<String> columns;
  private HashSet<String> referencedColumns;
  private String sqlText;
  private HashSet<ReferencedObject> referencedObjects;
}
