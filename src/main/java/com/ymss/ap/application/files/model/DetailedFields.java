package com.ymss.ap.application.files.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashSet;

/**
 * Container for detailed fields extracted in phase 2 of chunked parsing.
 * Each field is extracted via a separate LLM call to handle large SQL statements.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DetailedFields {
  private HashSet<String> columns;
  private HashSet<String> referencedColumns;
  private String sqlText;
  private HashSet<ReferencedObject> referencedObjects;
}
