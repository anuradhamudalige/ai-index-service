package com.ymss.ap.application.indexing;

import com.ymss.ap.application.files.model.BatchJobStatus;
import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.application.files.model.ProcessingStatus;
import com.ymss.ap.application.files.model.SqlMetaData;
import com.ymss.ap.application.files.service.BatchJobService;
import com.ymss.ap.application.files.util.FileUtility;
import com.ymss.ap.application.indexing.configuration.GitHubPathProperties;
import com.ymss.ap.application.indexing.configuration.IndexUploadProperties;
import com.ymss.ap.application.indexing.model.AiSearchSqlIndexDocument;
import com.ymss.ap.application.indexing.model.ReferencedObjectDocument;
import com.ymss.ap.external.api.azure.openai.OpenAiProvider;
import com.ymss.ap.external.persistence.FileMetaDataRepository;
import com.ymss.ap.external.persistence.SqlMetaDataRepository;
import com.ymss.ap.external.persistence.sqlserver.batchJob.entity.BatchJobEntity;
import com.ymss.ap.external.persistence.sqlserver.batchJob.repository.BatchJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Implementation of IndexUploadService for uploading SQL metadata to Azure AI Search.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IndexUploadManager implements IndexUploadService {

  private final OpenAiProvider openAiProvider;
  private final SqlMetaDataRepository sqlMetaDataRepository;
  private final FileMetaDataRepository fileMetaDataRepository;
  private final BatchJobService batchJobService;
  private final BatchJobRepository batchJobRepository;
  private final IndexUploadExecutor indexUploadExecutor;
  private final IndexUploadProperties properties;
  private final GitHubPathProperties gitHubPathProperties;

  @Override
  @Transactional
  public String startIndexUpload(String indexName) {
    log.info("Starting index upload for index: {}", indexName);

    // Validate index exists
    if (!openAiProvider.validateIndexExists(indexName)) {
      throw new IllegalArgumentException("Index '" + indexName + "' does not exist");
    }

    // Create batch job
    String jobId = UUID.randomUUID().toString();

    BatchJobEntity job = BatchJobEntity.builder()
      .jobId(jobId)
      .status(BatchJobStatus.QUEUED)
      .createdAt(LocalDateTime.now())
      .build();

    batchJobRepository.save(job);
    log.info("Created batch job with ID: {} for index upload to '{}'", jobId, indexName);

    // Trigger async execution
    indexUploadExecutor.executeAsync(jobId, indexName);
    log.info("Submitted job {} for async index upload execution", jobId);

    return jobId;
  }

  @Override
  @Transactional
  public void executeIndexUpload(String jobId, String indexName) {
    log.info("Executing index upload for job: {}, index: {}", jobId, indexName);

    try {
      // Update job status to PROCESSING
      updateJobStatus(jobId, BatchJobStatus.PROCESSING, null, LocalDateTime.now());

      int pageNumber = 0;
      int totalProcessed = 0;
      int totalSuccessful = 0;
      int totalFailed = 0;
      boolean hasMore = true;

      while (hasMore) {
        Pageable pageable = PageRequest.of(pageNumber, properties.getBatchSize());
        Page<SqlMetaData> page = sqlMetaDataRepository.findByStatus(ProcessingStatus.QUEUED, pageable);

        if (page.isEmpty()) {
          hasMore = false;
          continue;
        }

        log.info("Processing page {} with {} records", pageNumber, page.getNumberOfElements());

        // Process documents in this page
        List<SqlMetaData> sqlMetaDataList = page.getContent();
        List<DocumentUploadResult> results = processDocumentBatch(sqlMetaDataList, indexName);

        // Update statistics
        totalProcessed += results.size();
        totalSuccessful += (int) results.stream().filter(DocumentUploadResult::isSuccess).count();
        totalFailed += (int) results.stream().filter(r -> !r.isSuccess()).count();

        // Update batch job progress
        batchJobService.updateJobProgress(jobId,
          (int) page.getTotalElements(),
          totalProcessed,
          totalSuccessful,
          totalFailed);

        // Update individual record statuses
        updateRecordStatuses(results);

        pageNumber++;
        hasMore = page.hasNext();
      }

      // Mark job as completed
      updateJobStatus(jobId, BatchJobStatus.COMPLETED, null, null);
      log.info("Index upload completed for job: {}. Total: {}, Successful: {}, Failed: {}",
        jobId, totalProcessed, totalSuccessful, totalFailed);

    } catch (Exception e) {
      log.error("Index upload failed for job: {}", jobId, e);
      String errorMessage = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
      updateJobStatus(jobId, BatchJobStatus.FAILED, errorMessage, null);
      throw new RuntimeException("Index upload failed: " + e.getMessage(), e);
    }
  }

  /**
   * Update batch job status directly via repository.
   *
   * @param jobId        the job ID
   * @param status       the new status
   * @param errorMessage optional error message
   * @param startedAt    optional started timestamp
   */
  @Transactional
  protected void updateJobStatus(String jobId, BatchJobStatus status, String errorMessage, LocalDateTime startedAt) {
    batchJobRepository.findByJobId(jobId).ifPresent(job -> {
      job.setStatus(status);
      if (errorMessage != null) {
        job.setErrorMessage(errorMessage.length() > 2000 ? errorMessage.substring(0, 2000) : errorMessage);
      }
      if (startedAt != null) {
        job.setStartedAt(startedAt);
      }
      if (status == BatchJobStatus.COMPLETED ||
        status == BatchJobStatus.FAILED ||
        status == BatchJobStatus.CANCELLED) {
        job.setCompletedAt(LocalDateTime.now());
      }
      batchJobRepository.save(job);
      log.info("Updated job {} status to {}", jobId, status);
    });
  }

  /**
   * Process a batch of SQL metadata records: generate embeddings and upload to index.
   */
  private List<DocumentUploadResult> processDocumentBatch(List<SqlMetaData> sqlMetaDataList, String indexName) {
    List<DocumentUploadResult> results = new ArrayList<>();
    List<AiSearchSqlIndexDocument> documentsToUpload = new ArrayList<>();

    // Use thread pool for concurrent embedding generation
    ExecutorService executor = Executors.newFixedThreadPool(properties.getMaxConcurrentEmbeddingThreads());
    List<CompletableFuture<DocumentUploadResult>> futures = new ArrayList<>();

    for (SqlMetaData sqlMetaData : sqlMetaDataList) {
      CompletableFuture<DocumentUploadResult> future = CompletableFuture.supplyAsync(() -> {
        try {
          // Generate embedding and create document
          AiSearchSqlIndexDocument document = createSearchDocument(sqlMetaData);
          return new DocumentUploadResult(sqlMetaData.getId(), document, true, null);
        } catch (Exception e) {
          log.error("Failed to process document for sql_metadata id: {}", sqlMetaData.getId(), e);
          return new DocumentUploadResult(sqlMetaData.getId(), null, false, e.getMessage());
        }
      }, executor);
      futures.add(future);
    }

    // Wait for all embedding generation to complete
    try {
      CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
        .get(properties.getEmbeddingTimeoutSeconds(), TimeUnit.SECONDS);

      // Collect results
      for (CompletableFuture<DocumentUploadResult> future : futures) {
        DocumentUploadResult result = future.get();
        results.add(result);
        if (result.isSuccess() && result.getDocument() != null) {
          documentsToUpload.add(result.getDocument());
        }
      }

    } catch (TimeoutException e) {
      log.error("Timeout waiting for embedding generation to complete", e);
      futures.forEach(f -> f.cancel(true));
      results.forEach(r -> {
        if (!r.isSuccess()) {
          r.setErrorMessage("Timeout during embedding generation");
        }
      });
    } catch (Exception e) {
      log.error("Error during embedding generation", e);
      results.forEach(r -> {
        if (!r.isSuccess()) {
          r.setErrorMessage("Error during embedding generation: " + e.getMessage());
        }
      });
    } finally {
      executor.shutdown();
    }

    // Upload documents in batches
    if (!documentsToUpload.isEmpty()) {
      uploadDocumentsInBatches(documentsToUpload, indexName, results);
    }

    return results;
  }

  /**
   * Upload documents to Azure AI Search in batches of uploadBatchSize.
   */
  private void uploadDocumentsInBatches(List<AiSearchSqlIndexDocument> documents, String indexName,
                                        List<DocumentUploadResult> results) {
    int batchSize = properties.getUploadBatchSize();
    for (int i = 0; i < documents.size(); i += batchSize) {
      int end = Math.min(i + batchSize, documents.size());
      List<AiSearchSqlIndexDocument> batch = documents.subList(i, end);

      try {
        openAiProvider.uploadDocuments(indexName, batch);
        log.info("Successfully uploaded batch of {} documents to index '{}'", batch.size(), indexName);
        for (AiSearchSqlIndexDocument doc : batch) {
          results.stream()
            .filter(r -> r.getDocument() != null && r.getDocument().getId().equals(doc.getId()))
            .forEach(r -> r.setSuccess(true));
        }
      } catch (Exception e) {
        log.error("Failed to upload batch of {} documents to index '{}'", batch.size(), indexName, e);
        // Mark these documents as failed
        for (AiSearchSqlIndexDocument doc : batch) {
          results.stream()
            .filter(r -> r.getDocument() != null && r.getDocument().getId().equals(doc.getId()))
            .forEach(r -> {
              r.setSuccess(false);
              r.setErrorMessage("Upload failed: " + e.getMessage());
            });
        }
      }
    }
  }

  /**
   * Create an AiSearchDocument from SqlMetaData.
   */
  private AiSearchSqlIndexDocument createSearchDocument(SqlMetaData sqlMetaData) {
    // Fetch file metadata
    FileMetaData fileMetaData = fileMetaDataRepository.findById(sqlMetaData.getFileMetadataId())
      .orElseThrow(() -> new IllegalStateException("File metadata not found for id: " + sqlMetaData.getFileMetadataId()));

    // Generate embedding text
    String embeddingText = generateEmbeddingText(sqlMetaData);
    List<Float> embedding = openAiProvider.getEmbedding(embeddingText);

    // Parse columns and referenced columns
    List<String> columns = parseStringList(sqlMetaData.getColumns());
    List<String> referencedColumns = parseStringList(sqlMetaData.getReferencedColumns());

    // Convert referenced objects
    List<ReferencedObjectDocument> referencedObjectDocs = sqlMetaData.getReferencedObjects() != null
      ? sqlMetaData.getReferencedObjects().stream()
      .map(ro -> ReferencedObjectDocument.builder()
        .objectType(ro.getType())
        .objectName(ro.getName())
        .build())
      .collect(Collectors.toList())
      : new ArrayList<>();

    // Generate referenced objects text
    String referencedObjectsText = sqlMetaData.getReferencedObjects() != null
      ? sqlMetaData.getReferencedObjects().stream()
      .map(ro -> ro.getType() + ":" + ro.getName())
      .collect(Collectors.joining(", "))
      : "";

    return AiSearchSqlIndexDocument.builder()
      .id(String.valueOf(sqlMetaData.getId()))
      .entityType(sqlMetaData.getEntityType())
      .entityName(sqlMetaData.getEntityName())
      .columns(columns)
      .referencedObjects(referencedObjectDocs)
      .referencedColumns(referencedColumns)
      .sqlText(sqlMetaData.getSqlText())
      .embedding(embedding)
      .businessDescription(sqlMetaData.getBusinessDescription())
      .filePath(FileUtility.transformToGitHubUrl(
        fileMetaData.getFilePath(),
        gitHubPathProperties.getRootPath()))
      .referencedObjectsText(referencedObjectsText)
      .lastModified(fileMetaData.getLastModified() != null
        ? OffsetDateTime.ofInstant(fileMetaData.getLastModified(), ZoneOffset.UTC)
        : null)
      .build();
  }

  /**
   * Generate embedding text from SQL metadata using template-based concatenation.
   */
  private String generateEmbeddingText(SqlMetaData sqlMetaData) {
    StringBuilder sb = new StringBuilder();

    // Entity information
    if (sqlMetaData.getEntityType() != null && sqlMetaData.getEntityName() != null) {
      sb.append("Entity: ").append(sqlMetaData.getEntityType())
        .append(" - ").append(sqlMetaData.getEntityName()).append("\n");
    }

    // Business description
    if (sqlMetaData.getBusinessDescription() != null && !sqlMetaData.getBusinessDescription().isEmpty()) {
      sb.append("Business Description: ").append(sqlMetaData.getBusinessDescription()).append("\n");
    }

    // SQL text
    if (sqlMetaData.getSqlText() != null && !sqlMetaData.getSqlText().isEmpty()) {
      sb.append("SQL: ").append(sqlMetaData.getSqlText()).append("\n");
    }

    // Referenced objects
    if (sqlMetaData.getReferencedObjects() != null && !sqlMetaData.getReferencedObjects().isEmpty()) {
      String refsText = sqlMetaData.getReferencedObjects().stream()
        .map(ro -> ro.getType() + ":" + ro.getName())
        .collect(Collectors.joining(", "));
      sb.append("Referenced Objects: ").append(refsText).append("\n");
    }

    // Referenced columns
    if (sqlMetaData.getReferencedColumns() != null && !sqlMetaData.getReferencedColumns().isEmpty()) {
      sb.append("Referenced Columns: ").append(sqlMetaData.getReferencedColumns()).append("\n");
    }

    return sb.toString().trim();
  }

  /**
   * Parse comma-separated string into list.
   */
  private List<String> parseStringList(String input) {
    if (input == null || input.trim().isEmpty()) {
      return new ArrayList<>();
    }
    return Arrays.stream(input.split(","))
      .map(String::trim)
      .filter(s -> !s.isEmpty())
      .collect(Collectors.toList());
  }

  /**
   * Update the status of SQL metadata records based on upload results.
   */
  private void updateRecordStatuses(List<DocumentUploadResult> results) {
    for (DocumentUploadResult result : results) {
      if (result.isSuccess()) {
        sqlMetaDataRepository.updateStatus(result.getSqlMetadataId(), ProcessingStatus.INDEXED, null);
      } else {
        sqlMetaDataRepository.updateStatus(result.getSqlMetadataId(), ProcessingStatus.ERROR, result.getErrorMessage());
      }
    }
  }

  /**
   * Internal class to track document upload results.
   */
  private static class DocumentUploadResult {
    private final Long sqlMetadataId;
    private final AiSearchSqlIndexDocument document;
    private boolean success;
    private String errorMessage;

    public DocumentUploadResult(Long sqlMetadataId, AiSearchSqlIndexDocument document, boolean success, String errorMessage) {
      this.sqlMetadataId = sqlMetadataId;
      this.document = document;
      this.success = success;
      this.errorMessage = errorMessage;
    }

    public Long getSqlMetadataId() {
      return sqlMetadataId;
    }

    public AiSearchSqlIndexDocument getDocument() {
      return document;
    }

    public boolean isSuccess() {
      return success;
    }

    public void setSuccess(boolean success) {
      this.success = success;
    }

    public String getErrorMessage() {
      return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
      this.errorMessage = errorMessage;
    }
  }
}
