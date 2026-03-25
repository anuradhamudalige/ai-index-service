package com.ymss.ap.external.persistence.sqlserver.fileMetaData.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * JPA entity for file_metadata table in SQL Server.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "file_metadata")
public class FileMetadataEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private String fileName;

  @Column(nullable = false)
  private String extension;

  @Column(nullable = false)
  private String filePath;

  @Column(nullable = false)
  private String status;

  @Column(nullable = false)
  private long size;

  @Column(nullable = false)
  private Instant lastModified;

  @Column(nullable = false, length = 64)
  private String checksum;

  @Column(nullable = false)
  private Integer retryCount;

  @Column(columnDefinition = "TEXT")
  private String errorMessage;
}
