package com.ymss.ap.external.persistence.sqlserver.batchJob.entity;

import com.ymss.ap.application.files.model.BatchJobStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Entity representing an asynchronous batch job for SQL file processing.
 * Tracks job status, progress, and metrics.
 */
@Entity
@Table(name = "batch_job")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchJobEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "job_id", unique = true, nullable = false, length = 36)
  private String jobId;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private BatchJobStatus status;

  @Column(name = "total_files")
  private Integer totalFiles;

  @Column(name = "processed_files")
  private Integer processedFiles;

  @Column(name = "successful_files")
  private Integer successfulFiles;

  @Column(name = "failed_files")
  private Integer failedFiles;

  @Column(name = "error_message", length = 2000)
  private String errorMessage;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;

  @Column(name = "started_at")
  private LocalDateTime startedAt;

  @Column(name = "completed_at")
  private LocalDateTime completedAt;

  @Column(name = "max_concurrent_threads")
  private Integer maxConcurrentThreads;

  @Column(name = "batch_size")
  private Integer batchSize;

  @PrePersist
  protected void onCreate() {
    if (createdAt == null) {
      createdAt = LocalDateTime.now();
    }
    if (status == null) {
      status = BatchJobStatus.QUEUED;
    }
  }

  /**
   * Calculate job progress percentage.
   *
   * @return progress percentage (0-100)
   */
  public double getProgress() {
    if (totalFiles == null || totalFiles == 0) {
      return 0.0;
    }
    if (processedFiles == null) {
      return 0.0;
    }
    return (processedFiles * 100.0) / totalFiles;
  }

  /**
   * Calculate job duration in seconds.
   *
   * @return duration in seconds, or null if not started
   */
  public Long getDurationSeconds() {
    if (startedAt == null) {
      return null;
    }
    LocalDateTime endTime = completedAt != null ? completedAt : LocalDateTime.now();
    return Duration.between(startedAt, endTime).getSeconds();
  }

}
