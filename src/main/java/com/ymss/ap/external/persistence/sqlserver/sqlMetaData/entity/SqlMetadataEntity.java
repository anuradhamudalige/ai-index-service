package com.ymss.ap.external.persistence.sqlserver.sqlMetaData.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * JPA entity for sql_metadata table in SQL Server.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "sql_metadata")
public class SqlMetadataEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "file_metadata_id", nullable = false, unique = true)
  private Long fileMetadataId;

  @Column(name = "entity_type")
  private String entityType;

  @Column(name = "entity_name")
  private String entityName;

  @Column(name = "operation")
  private String operation;

  @Column(name = "referenced_objects", columnDefinition = "TEXT")
  private String referencedObjects;

  @Column(name = "columns", columnDefinition = "TEXT")
  private String columns;

  @Column(name = "[schema]", columnDefinition = "TEXT")
  private String schema;

  @Column(name = "referenced_columns", columnDefinition = "TEXT")
  private String referencedColumns;

  @Column(name = "sql_text", columnDefinition = "TEXT")
  private String sqlText;

  @Column(name = "business_description", columnDefinition = "TEXT")
  private String businessDescription;

  @Builder.Default
  @Column(name = "status", nullable = false)
  private String status = "QUEUED";

  @Column(name = "error_message")
  private String errorMessage;

  @Column(name = "created_at", updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at")
  private Instant updatedAt;

  @PrePersist
  public void prePersist() {
    Instant now = Instant.now();
    createdAt = now;
    updatedAt = now;
  }

  @PreUpdate
  public void preUpdate() {
    updatedAt = Instant.now();
  }
}
