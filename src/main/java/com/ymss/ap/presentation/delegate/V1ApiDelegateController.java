package com.ymss.ap.presentation.delegate;

import com.ymss.ap.application.files.service.BatchJobService;
import com.ymss.ap.application.files.service.FileMetaDataService;
import com.ymss.ap.application.files.service.SqlFileProcessingManager;
import com.ymss.ap.application.indexing.AiIndexingService;
import com.ymss.ap.application.indexing.IndexUploadService;
import com.ymss.ap.external.persistence.sqlserver.batchJob.entity.BatchJobEntity;
import com.ymss.ap.presentation.mapper.AiIndexMapper;
import com.ymss.ap.presentation.mapper.FileMetadataResponseMapper;
import com.ymss.ap.presentation.model.IndexOperationResult;
import com.ymss.ap.swagger.api.V1ApiDelegate;
import com.ymss.ap.swagger.model.BatchJobResponse;
import com.ymss.ap.swagger.model.BatchJobStatusResponse;
import com.ymss.ap.swagger.model.CreateIndexRequest;
import com.ymss.ap.swagger.model.FileMetadataDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;


@RequiredArgsConstructor
@Component
@Slf4j
public class V1ApiDelegateController implements V1ApiDelegate {
  private final FileMetaDataService fileMetaDataService;
  private final AiIndexingService aiIndexingService;
  private final SqlFileProcessingManager sqlFileProcessingManager;
  private final BatchJobService batchJobService;
  private final IndexUploadService indexUploadService;

  @Override
  public ResponseEntity<FileMetadataDto> getFileMetadataById(Integer id) {
    return fileMetaDataService.findById(Long.valueOf(id))
      .map(FileMetadataResponseMapper.INSTANCE::from)
      .map(ResponseEntity::ok)
      .orElse(ResponseEntity.notFound().build());
  }

  @Override
  public ResponseEntity<Void> buildAzureAiIndex(CreateIndexRequest createIndexRequest) {
    // Map swagger CreateIndexRequest to internal AiIndex model
    var aiIndex = AiIndexMapper.INSTANCE.from(createIndexRequest);
    IndexOperationResult result = aiIndexingService.createIndex(aiIndex);
    if ("SUCCESS".equals(result.getStatus())) {
      return ResponseEntity.status(HttpStatus.CREATED).build();
    } else if ("ERROR".equals(result.getStatus())) {
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    } else {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }
  }

  @Override
  public ResponseEntity<Void> deleteAzureAiIndex(String name) {
    IndexOperationResult result = aiIndexingService.deleteIndex(name);
    if ("SUCCESS".equals(result.getStatus())) {
      return ResponseEntity.ok().build();
    } else if ("NOT_FOUND".equals(result.getStatus())) {
      return ResponseEntity.notFound().build();
    } else {
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }
  }

  @Override
  public ResponseEntity<BatchJobResponse> triggerSqlParsing() {
    log.info("Received request to trigger SQL file parsing on thread: {}", Thread.currentThread().getName());
    try {
      String jobId = batchJobService.submitJob();
      log.info("Returning immediately with job ID: {} (async processing started in background)", jobId);

      BatchJobResponse response = new BatchJobResponse()
        .jobId(jobId)
        .status(BatchJobResponse.StatusEnum.QUEUED);

      return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    } catch (Exception e) {
      log.error("Failed to trigger SQL file parsing", e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }
  }

  @Override
  public ResponseEntity<BatchJobStatusResponse> getBatchJobStatus(String jobId) {
    log.info("Received request to get status for job: {}", jobId);
    try {
      BatchJobEntity job = batchJobService.getJobStatus(jobId);
      if (job == null) {
        log.warn("Job not found: {}", jobId);
        return ResponseEntity.notFound().build();
      }

      BatchJobStatusResponse response = new BatchJobStatusResponse()
        .jobId(job.getJobId())
        .status(BatchJobStatusResponse.StatusEnum.valueOf(job.getStatus().name()))
        .totalFiles(job.getTotalFiles())
        .processedFiles(job.getProcessedFiles())
        .successfulFiles(job.getSuccessfulFiles())
        .failedFiles(job.getFailedFiles())
        .progress(job.getProgress())
        .durationSeconds(job.getDurationSeconds())
        .errorMessage(job.getErrorMessage())
        .createdAt(job.getCreatedAt() != null ? OffsetDateTime.of(job.getCreatedAt(), ZoneOffset.UTC) : null)
        .startedAt(job.getStartedAt() != null ? OffsetDateTime.of(job.getStartedAt(), ZoneOffset.UTC) : null)
        .completedAt(job.getCompletedAt() != null ? OffsetDateTime.of(job.getCompletedAt(), ZoneOffset.UTC) : null);

      return ResponseEntity.ok(response);
    } catch (Exception e) {
      log.error("Failed to get job status for: {}", jobId, e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }
  }

  @Override
  public ResponseEntity<Void> retrySqlParsing() {
    log.info("Received request to retry failed SQL file parsing");
    try {
      sqlFileProcessingManager.retryFailedFiles();
      log.info("SQL file retry triggered successfully");
      return ResponseEntity.accepted().build();
    } catch (Exception e) {
      log.error("Failed to retry SQL file parsing", e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }
  }

  @Override
  public ResponseEntity<BatchJobResponse> uploadToAzureAiIndex(String indexName) {
    log.info("Received request to upload documents to index: {} on thread: {}", indexName, Thread.currentThread().getName());
    try {
      // Validate input
      if (indexName == null || indexName.trim().isEmpty()) {
        log.warn("Invalid index name provided: {}", indexName);
        return ResponseEntity.badRequest().build();
      }

      // Start index upload job
      String jobId = indexUploadService.startIndexUpload(indexName);
      log.info("Returning immediately with job ID: {} (async index upload started in background)", jobId);

      BatchJobResponse response = new BatchJobResponse()
        .jobId(jobId)
        .status(BatchJobResponse.StatusEnum.QUEUED);

      return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);

    } catch (IllegalArgumentException e) {
      log.error("Invalid request for index upload: {}", e.getMessage());
      return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    } catch (RuntimeException e) {
      if (e.getMessage() != null && e.getMessage().contains("does not exist")) {
        log.error("Index '{}' not found", indexName);
        return ResponseEntity.notFound().build();
      }
      log.error("Failed to start index upload for '{}'", indexName, e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    } catch (Exception e) {
      log.error("Unexpected error during index upload for '{}'", indexName, e);
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }
  }
}
