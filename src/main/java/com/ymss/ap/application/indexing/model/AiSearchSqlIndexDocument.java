package com.ymss.ap.application.indexing.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Azure AI Search document model for SQL metadata indexing.
 * Maps to the ai-index schema with vector embeddings and semantic search support.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiSearchSqlIndexDocument {

  /**
   * Unique identifier for the document (sql_metadata.id).
   */
  @JsonProperty("id")
  private String id;

  /**
   * Type of SQL entity (TABLE, VIEW, PROCEDURE, FUNCTION, etc.).
   */
  @JsonProperty("entityType")
  private String entityType;

  /**
   * Name of the SQL entity.
   */
  @JsonProperty("entityName")
  private String entityName;

  /**
   * List of column names in the entity.
   */
  @JsonProperty("columns")
  private List<String> columns;

  /**
   * Referenced database objects (tables, views, procedures).
   */
  @JsonProperty("referencedObjects")
  private List<ReferencedObjectDocument> referencedObjects;

  /**
   * List of referenced column names (fully qualified: schema.table.column).
   */
  @JsonProperty("referencedColumns")
  private List<String> referencedColumns;

  /**
   * Full SQL text of the statement.
   */
  @JsonProperty("sqlText")
  private String sqlText;

  /**
   * Vector embedding (1536 dimensions for Azure OpenAI text-embedding-ada-002).
   */
  @JsonProperty("embedding")
  private List<Float> embedding;

  /**
   * Business description of the SQL entity.
   */
  @JsonProperty("businessDescription")
  private String businessDescription;

  /**
   * File path of the source SQL file.
   */
  @JsonProperty("filePath")
  private String filePath;

  /**
   * Searchable text representation of referenced objects.
   */
  @JsonProperty("referencedObjectsText")
  private String referencedObjectsText;

  /**
   * Last modification timestamp from file metadata.
   */
  @JsonProperty("lastModified")
  private OffsetDateTime lastModified;
}
