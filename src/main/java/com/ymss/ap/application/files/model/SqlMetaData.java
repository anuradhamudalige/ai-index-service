package com.ymss.ap.application.files.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Model representing parsed SQL metadata for a file.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SqlMetaData {
  private Long id;
  private Long fileMetadataId;
  private String entityType;
  private String entityName;
  private String operation;
  private List<ReferencedObject> referencedObjects;
  private String referencedObjectsText; // json-stringified
  private String referencedColumns; // comma-separated
  private String columns; // comma-separated
  private String sqlText; // The actual SQL statement text
  private ProcessingStatus status;
  private String businessDescription;
  private String errorMessage;
  private Instant createdAt;
  private Instant updatedAt;
}

