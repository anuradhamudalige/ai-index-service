package com.ymss.ap.application.files.service;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.reflect.TypeToken;
import com.ymss.ap.application.files.configuration.PromptConfiguration;
import com.ymss.ap.application.files.configuration.SqlParserProperties;
import com.ymss.ap.application.files.model.*;
import com.ymss.ap.application.files.util.FileUtility;
import com.ymss.ap.application.files.util.SqlContentSanitizer;
import com.ymss.ap.application.files.util.SqlMetaDataUtility;
import com.ymss.ap.external.api.azure.openai.OpenAiProvider;
import com.ymss.ap.external.api.azure.openai.exception.OpenAiTimeoutException;
import com.ymss.ap.external.api.azure.openai.model.ChatCompletionResult;
import com.ymss.ap.external.exceptions.ContentFilterException;
import com.ymss.ap.external.persistence.FileMetaDataBatchRepository;
import com.ymss.ap.external.persistence.sqlserver.batchJob.repository.BatchJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SqlFileProcessingManager implements SqlFileProcessingService {
  private final SqlFileDataService sqlFileDataService;
  private final FileMetaDataBatchRepository fileMetaDataBatchRepository;
  private final SqlParserProperties sqlParserProperties;
  private final PromptConfiguration promptConfiguration;
  private final OpenAiProvider openAiProvider;
  private final SqlMetaDataChatResponseParser parser;
  private final LightweightSqlMetadataParser lightweightParser;
  private final DetailedFieldParser detailedFieldParser;
  private final BatchJobRepository batchJobRepository;
  private final Gson gson;

  @Override
  public void processSqlFiles(String jobId) {
    log.info("Starting SQL file processing for job: {}", jobId);

    // Fetch files in a short-lived read-only transaction to avoid connection leak
    List<FileMetaData> files = sqlFileDataService.fetchFilesToProcess();

    log.info("Found {} files to process", files.size());
    int batchSize = sqlParserProperties.getBatchSize();
    List<List<FileMetaData>> batches = new ArrayList<>();
    for (int i = 0; i < files.size(); i += batchSize) {
      batches.add(files.subList(i, Math.min(i + batchSize, files.size())));
    }

    // Use fixed thread pool with max concurrent threads to prevent overwhelming Azure OpenAI
    int maxConcurrentThreads = sqlParserProperties.getMaxConcurrentThreads();
    long delayBetweenFiles = sqlParserProperties.getDelayBetweenFilesMs();

    log.info("Using {} concurrent threads with {}ms delay between files", maxConcurrentThreads, delayBetweenFiles);

    // Update job with total files count
    updateJobProgress(jobId, files.size(), 0, 0, 0);

    // Track overall progress across all batches
    int totalProcessed = 0;
    int totalSuccessful = 0;
    int totalFailed = 0;

    try (ExecutorService executor = Executors.newFixedThreadPool(maxConcurrentThreads)) {
      for (int batchIndex = 0; batchIndex < batches.size(); batchIndex++) {
        List<FileMetaData> batch = batches.get(batchIndex);
        log.info("Processing batch {}/{} with {} files", batchIndex + 1, batches.size(), batch.size());

        // Thread-safe collections for tracking results
        ConcurrentHashMap<Long, Boolean> successfulIds = new ConcurrentHashMap<>();
        ConcurrentHashMap<Long, String> failedFiles = new ConcurrentHashMap<>();
        List<Future<FileProcessingResult>> futures = new ArrayList<>();

        // Submit files to executor with delay between submissions
        for (FileMetaData file : batch) {
          Future<FileProcessingResult> future = executor.submit(() -> processFile(file));
          futures.add(future);

          // Add delay between file submissions to avoid rate limiting
          if (delayBetweenFiles > 0) {
            try {
              Thread.sleep(delayBetweenFiles);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
              log.warn("Interrupted during delay between file submissions");
            }
          }
        }

        // Collect all results from all files in this batch
        int batchMetadataCount = 0;
        for (Future<FileProcessingResult> future : futures) {
          try {
            FileProcessingResult result = future.get();
            if (result.isSuccess()) {
              successfulIds.put(result.getFileId(), true);
              batchMetadataCount += result.getMetadataCount();
              totalSuccessful++;
            } else {
              failedFiles.put(result.getFileId(), result.getErrorMessage());
              totalFailed++;
            }

            // Update job progress after each file
            totalProcessed++;
            updateJobProgress(jobId, files.size(),
              totalProcessed, totalSuccessful, totalFailed);

          } catch (Exception e) {
            log.error("Failed to process file in batch {}: {}", batchIndex + 1, e.getMessage());
            totalFailed++;
            totalProcessed++;
          }
        }

        // Batch update status for all successful files
        if (!successfulIds.isEmpty()) {
          List<Long> successIds = new ArrayList<>(successfulIds.keySet());
          int updated = fileMetaDataBatchRepository.batchUpdateStatus(successIds, "QUEUED");
          log.info("Batch updated {} successful files to QUEUED status", updated);
        }

        // Batch update status and error for all failed files
        if (!failedFiles.isEmpty()) {
          int updated = fileMetaDataBatchRepository.batchUpdateStatusAndError(failedFiles);
          log.info("Batch updated {} failed files to ERROR status", updated);
        }

        log.info("Batch {}/{} processed: {} successful, {} failed, {} total metadata entries",
          batchIndex + 1, batches.size(), successfulIds.size(), failedFiles.size(), batchMetadataCount);
      }
    } catch (Exception e) {
      log.error("Exception during SQL file processing: {}", e.getMessage(), e);
      throw new RuntimeException("SQL file processing failed", e);
    }
    log.info("SQL file processing completed");
  }

  /**
   * Retry processing of files that previously failed with ERROR status.
   * Only retries files where retry_count is less than maxRetries threshold.
   * Increments retry_count before attempting to process.
   */
  @Override
  public void retryFailedFiles() {
    log.info("Starting retry of failed SQL files");
    int maxRetries = sqlParserProperties.getMaxRetries();

    // Fetch and update files in short-lived transactions to avoid connection leak
    List<FileMetaData> errorFiles = sqlFileDataService.fetchFilesForRetry(maxRetries);

    log.info("Found {} ERROR files eligible for retry (retry_count < {})", errorFiles.size(), maxRetries);

    if (errorFiles.isEmpty()) {
      log.info("No files to retry. Exiting retry process.");
      return;
    }

    // Increment retry count and reset status to INIT for processing
    for (FileMetaData file : errorFiles) {
      Integer newRetryCount = (file.getRetryCount() != null ? file.getRetryCount() : 0) + 1;
      file.setRetryCount(newRetryCount);
      file.setStatus("INIT");
      file.setErrorMessage(null); // Clear previous error message
      log.info("Preparing file {} (id={}) for retry attempt {}/{}", file.getFilePath(), file.getId(), newRetryCount, maxRetries);
    }

    // Save updates in short-lived transaction
    sqlFileDataService.updateFilesForRetry(errorFiles);

    log.info("Updated {} files to INIT status for retry", errorFiles.size());

    // Process retry files using same batching logic as normal processing
    int batchSize = sqlParserProperties.getBatchSize();
    List<List<FileMetaData>> batches = new ArrayList<>();
    for (int i = 0; i < errorFiles.size(); i += batchSize) {
      batches.add(errorFiles.subList(i, Math.min(i + batchSize, errorFiles.size())));
    }

    int maxConcurrentThreads = sqlParserProperties.getMaxConcurrentThreads();
    long delayBetweenFiles = sqlParserProperties.getDelayBetweenFilesMs();

    log.info("Using {} concurrent threads with {}ms delay between files for retry", maxConcurrentThreads, delayBetweenFiles);

    try (ExecutorService executor = Executors.newFixedThreadPool(maxConcurrentThreads)) {
      for (int batchIndex = 0; batchIndex < batches.size(); batchIndex++) {
        List<FileMetaData> batch = batches.get(batchIndex);
        log.info("Processing retry batch {}/{} with {} files", batchIndex + 1, batches.size(), batch.size());

        // Thread-safe collections for tracking results
        ConcurrentHashMap<Long, Boolean> successfulIds = new ConcurrentHashMap<>();
        ConcurrentHashMap<Long, String> failedFiles = new ConcurrentHashMap<>();
        List<Future<FileProcessingResult>> futures = new ArrayList<>();

        // Submit files to executor with delay between submissions
        for (FileMetaData file : batch) {
          Future<FileProcessingResult> future = executor.submit(() -> processFile(file));
          futures.add(future);

          // Add delay between file submissions to avoid rate limiting
          if (delayBetweenFiles > 0) {
            try {
              Thread.sleep(delayBetweenFiles);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
              log.warn("Interrupted during delay between file submissions");
            }
          }
        }

        // Collect all results from all files in this batch
        int totalProcessed = 0;
        for (Future<FileProcessingResult> future : futures) {
          try {
            FileProcessingResult result = future.get();
            if (result.isSuccess()) {
              successfulIds.put(result.getFileId(), true);
              totalProcessed += result.getMetadataCount();
            } else {
              failedFiles.put(result.getFileId(), result.getErrorMessage());
            }
          } catch (Exception e) {
            log.error("Failed to process file in retry batch {}: {}", batchIndex + 1, e.getMessage());
          }
        }

        // Batch update status for all successful files
        if (!successfulIds.isEmpty()) {
          List<Long> successIds = new ArrayList<>(successfulIds.keySet());
          int updated = fileMetaDataBatchRepository.batchUpdateStatus(successIds, "QUEUED");
          log.info("Batch updated {} successful retry files to QUEUED status", updated);
        }

        // Batch update status and error for all failed files
        if (!failedFiles.isEmpty()) {
          int updated = fileMetaDataBatchRepository.batchUpdateStatusAndError(failedFiles);
          log.info("Batch updated {} failed retry files to ERROR status", updated);
        }

        log.info("Retry batch {}/{} processed: {} successful, {} failed, {} total metadata entries",
          batchIndex + 1, batches.size(), successfulIds.size(), failedFiles.size(), totalProcessed);
      }
    } catch (Exception e) {
      log.error("Exception during retry SQL file processing: {}", e.getMessage(), e);
      throw new RuntimeException("Retry SQL file processing failed", e);
    }
    log.info("Retry of failed SQL files completed");
  }

  /**
   * Process a single SQL file: parse with OpenAI (outside transaction), then save to DB (in transaction).
   * This ensures database connections are not held during long-running OpenAI API calls.
   *
   * @param file the file metadata to process
   * @return FileProcessingResult indicating success or failure
   */
  public FileProcessingResult processFile(FileMetaData file) {
    try {
      log.debug("Parsing file: {} (id={})", file.getFilePath(), file.getId());
      Path path = Path.of(file.getFilePath());

      // Step 1: Call OpenAI APIs OUTSIDE of transaction (no DB connection held)
      List<SqlStatementInfo> allStatements = parseWithLLM(path, file.getSize());

      // Step 2: Convert statements to SqlMetaData
      List<SqlMetaData> metaDataList = new ArrayList<>();
      if (allStatements != null && !allStatements.isEmpty()) {
        for (SqlStatementInfo info : allStatements) {
          if (info == null || info.getSqlText().trim().isEmpty()) {
            continue;
          }
          SqlMetaData meta = SqlMetaData.builder()
            .fileMetadataId(file.getId())
            .entityType(info.getEntityType())
            .entityName(info.getEntityName())
            .operation(info.getOperation())
            .referencedColumns(String.join(",", info.getReferencedColumns()))
            .referencedObjects(info.getReferencedObjects().stream().toList())
            .columns(String.join(",", info.getColumns()))
            .sqlText(info.getSqlText())
            .businessDescription(buildBusinessDescription(info))
            .status(ProcessingStatus.QUEUED)
            .build();
          metaDataList.add(meta);
        }
      }

      // Step 3: Save to database in a NEW short-lived transaction
      if (!metaDataList.isEmpty()) {
        sqlFileDataService.saveMetaData(metaDataList);
        log.info("Saved {} SQL metadata entries for file {}", metaDataList.size(), file.getId());
      }

      log.info("File {} (id={}) parsed successfully with {} statements",
        file.getFilePath(), file.getId(), metaDataList.size());
      return FileProcessingResult.success(file.getId(), metaDataList.size());

    } catch (Exception e) {
      log.error("SQL parse error for file {}: {}", file.getFilePath(), e.getMessage(), e);
      // Truncate error message to fit in database
      String errorMsg = e.getMessage() != null
        ? e.getMessage().substring(0, Math.min(1000, e.getMessage().length()))
        : "Parse error";
      log.warn("File {} (id={}) marked for ERROR status", file.getFilePath(), file.getId());
      return FileProcessingResult.failure(file.getId(), errorMsg);
    }
  }

  /**
   * Parse SQL file with LLM. Detects truncation and falls back to chunked parsing if needed.
   * Also handles content filter false positives by stripping comments and retrying.
   *
   * @param path file path
   * @param size file size
   * @return list of SQL statement info
   * @throws Exception if parsing fails
   */
  private List<SqlStatementInfo> parseWithLLM(Path path, long size) throws Exception {
    String fileString = FileUtility.readFileCleanWhitespace(path, size);
    String USER_PROMPT = promptConfiguration.getDatabaseAnalysis().getUser().replace("{plSql_sql_file_content}", fileString);

    try {
      ChatCompletionResult<List<SqlStatementInfo>> result = openAiProvider.chatWithRetry(
        promptConfiguration.getDatabaseAnalysis().getSystem(),
        USER_PROMPT,
        3, 0.1, 0.0, 0.0, 0.9, 32000,
        parser);

      // Check if response was truncated (finish_reason=length means parsedResult will be null)
      if (result.isTruncated()) {
        log.warn("Response truncated for file {}, total_tokens={}, switching to chunked parsing",
          path.getFileName(), result.getTotalTokens());
        return parseWithLLMChunked(path, size, fileString);
      }

      // Null result could indicate a parsing error (shouldn't happen if not truncated, but defensive check)
      if (result.getParsedResult() == null) {
        log.error("Null parsed result for file {} despite finish_reason={}, attempting chunked parsing as fallback",
          path.getFileName(), result.getFinishReason());
        return parseWithLLMChunked(path, size, fileString);
      }

      // Empty list is valid - means file has no SQL statements (e.g., only comments)
      if (result.getParsedResult().isEmpty()) {
        log.info("No SQL statements found in file {} (empty array returned by LLM)", path.getFileName());
      }

      return result.getParsedResult();
    } catch (OpenAiTimeoutException e) {
      // Timeout after 600s (10 minutes) - retrying is pointless, immediately try chunked parsing
      log.error("Azure OpenAI request timed out after {} seconds for file {}. " +
          "This typically means the file is too large. Immediately switching to chunked parsing.",
        e.getTimeoutSeconds(), path.getFileName());
      try {
        return parseWithLLMChunked(path, size, fileString);
      } catch (OpenAiTimeoutException te) {
        // If chunked parsing also times out, there's a fundamental issue - mark as ERROR
        log.error("Chunked parsing also timed out for file {}. This requires manual investigation. " +
            "Possible causes: extremely complex SQL, Azure OpenAI service issues, or network problems.",
          path.getFileName());
        throw new RuntimeException(
          String.format("Both standard and chunked parsing timed out after %d seconds for file %s. " +
            "Manual investigation required.", e.getTimeoutSeconds(), path.getFileName()),
          te
        );
      }
    } catch (ContentFilterException e) {
      // Content filter triggered - try with sanitized content
      log.warn("Content filter triggered for file {}: {} ({})",
        path.getFileName(), e.getFilterType(), e.getErrorCode());
      log.info("Attempting retry with sanitized content for file {}", path.getFileName());
      return parseWithLLMSanitized(path, size, fileString);
    } catch (Exception e) {
      log.error("Error extracting database objects: {}", e.getMessage());
      throw e;
    }
  }

  /**
   * Parse SQL file with sanitized content to work around content filter false positives.
   * Applies SqlContentSanitizer to replace jailbreak-triggering patterns.
   *
   * @param path            file path
   * @param size            file size
   * @param originalContent original file content
   * @return list of SQL statement info
   * @throws Exception if parsing fails
   */
  private List<SqlStatementInfo> parseWithLLMSanitized(Path path, long size, String originalContent) throws Exception {
    // Sanitize content to avoid content filter triggers (e.g., EXECUTE IMMEDIATE -> EXEC_IMM)
    String sanitizedContent = SqlContentSanitizer.sanitizeForContentFilter(originalContent);
    String USER_PROMPT = promptConfiguration.getDatabaseAnalysis().getUser().replace("{plSql_sql_file_content}", sanitizedContent);

    try {
      ChatCompletionResult<List<SqlStatementInfo>> result = openAiProvider.chatWithRetry(
        promptConfiguration.getDatabaseAnalysis().getSystem(),
        USER_PROMPT,
        3, 0.1, 0.0, 0.0, 0.9, 32000,
        parser);

      // Check if response was truncated
      if (result.isTruncated()) {
        log.warn("Response truncated for sanitized file {}, total_tokens={}, switching to chunked parsing",
          path.getFileName(), result.getTotalTokens());
        return parseWithLLMChunked(path, size, sanitizedContent);
      }

      if (result.getParsedResult() == null) {
        log.error("Null parsed result for sanitized file {} despite finish_reason={}, attempting chunked parsing",
          path.getFileName(), result.getFinishReason());
        return parseWithLLMChunked(path, size, sanitizedContent);
      }

      if (result.getParsedResult().isEmpty()) {
        log.info("No SQL statements found in sanitized file {} (empty array returned by LLM)", path.getFileName());
      }

      log.info("Successfully parsed file {} with sanitized content", path.getFileName());
      return result.getParsedResult();
    } catch (OpenAiTimeoutException e) {
      // Timeout after 600s (10 minutes) - retrying is pointless, immediately try chunked parsing
      log.error("Azure OpenAI request timed out after {} seconds for file {}. " +
          "This typically means the file is too large. Immediately switching to chunked parsing.",
        e.getTimeoutSeconds(), path.getFileName());
      try {
        return parseWithLLMChunked(path, size, originalContent);
      } catch (OpenAiTimeoutException te) {
        // If chunked parsing also times out, there's a fundamental issue - mark as ERROR
        log.error("Chunked parsing also timed out for file {}. This requires manual investigation. " +
            "Possible causes: extremely complex SQL, Azure OpenAI service issues, or network problems.",
          path.getFileName());
        throw new RuntimeException(
          String.format("Both standard and chunked parsing timed out after %d seconds for file %s. " +
            "Manual investigation required.", e.getTimeoutSeconds(), path.getFileName()),
          te
        );
      }
    } catch (ContentFilterException e) {
      // Even sanitized content was filtered - this is a permanent failure
      log.error("Content filter still triggered after sanitization for file {}: {} ({})",
        path.getFileName(), e.getFilterType(), e.getErrorCode());
      throw new Exception("Content filtering error persists after sanitization: " + e.getMessage(), e);
    } catch (Exception e) {
      log.error("Error extracting database objects from sanitized content: {}", e.getMessage());
      throw e;
    }
  }

  /**
   * Chunked parsing strategy for large SQL files that exceed token limits.
   * Phase 1: Extract lightweight metadata (7 essential fields)
   * Phase 2: Extract detailed fields in parallel (columns, referencedColumns, sqlText, referencedObjects)
   *
   * @param path       file path
   * @param size       file size
   * @param fileString file content
   * @return list of SQL statement info
   * @throws Exception if chunked parsing fails
   */
  private List<SqlStatementInfo> parseWithLLMChunked(Path path, long size, String fileString) throws Exception {
    log.info("Starting chunked parsing for file: {}", path.getFileName());

    // Phase 1: Extract lightweight metadata
    String lightweightPrompt = promptConfiguration.getChunkedLightweightAnalysis().getUser()
      .replace("{plSql_sql_file_content}", fileString);

    ChatCompletionResult<List<LightweightSqlMetadata>> lightweightResult = openAiProvider.chatWithRetry(
      promptConfiguration.getChunkedLightweightAnalysis().getSystem(),
      lightweightPrompt,
      3, 0.1, 0.0, 0.0, 0.9, 32000,
      lightweightParser);

    List<LightweightSqlMetadata> lightweightList = lightweightResult.getParsedResult();

    if (lightweightList == null || lightweightList.isEmpty()) {
      log.error("Chunked parsing failed - no lightweight metadata extracted for file {}", path.getFileName());
      throw new RuntimeException("Chunked parsing failed: no statements found in phase 1");
    }

    log.info("Phase 1 complete: extracted {} lightweight metadata entries", lightweightList.size());

    // Phase 2: Extract detailed fields in parallel for each statement
    int maxParallelCalls = sqlParserProperties.getChunkedMaxParallelDetailCalls();
    ExecutorService executor = Executors.newFixedThreadPool(Math.min(maxParallelCalls, lightweightList.size() * 4));

    try {
      List<CompletableFuture<DetailedFieldsResult>> futures = new ArrayList<>();

      for (LightweightSqlMetadata lightweight : lightweightList) {
        String entityName = lightweight.getEntityName();

        // Submit 4 parallel tasks for each statement
        CompletableFuture<Map<String, JsonElement>> columnsFuture = CompletableFuture.supplyAsync(
          () -> extractDetailedField(fileString, entityName, "columns"), executor);

        CompletableFuture<Map<String, JsonElement>> refColumnsFuture = CompletableFuture.supplyAsync(
          () -> extractDetailedField(fileString, entityName, "referencedColumns"), executor);

        CompletableFuture<Map<String, JsonElement>> sqlTextFuture = CompletableFuture.supplyAsync(
          () -> extractDetailedField(fileString, entityName, "sqlText"), executor);

        CompletableFuture<Map<String, JsonElement>> refObjectsFuture = CompletableFuture.supplyAsync(
          () -> extractDetailedField(fileString, entityName, "referencedObjects"), executor);

        // Combine all 4 results for this statement
        CompletableFuture<DetailedFieldsResult> combined = CompletableFuture.allOf(
          columnsFuture, refColumnsFuture, sqlTextFuture, refObjectsFuture
        ).thenApply(v -> {
          try {
            Map<String, JsonElement> columns = columnsFuture.get();
            Map<String, JsonElement> refColumns = refColumnsFuture.get();
            Map<String, JsonElement> sqlText = sqlTextFuture.get();
            Map<String, JsonElement> refObjects = refObjectsFuture.get();

            return new DetailedFieldsResult(entityName, columns, refColumns, sqlText, refObjects);
          } catch (Exception e) {
            log.error("Failed to combine detailed fields for entity {}: {}", entityName, e.getMessage());
            throw new RuntimeException("Failed to extract detailed fields for " + entityName, e);
          }
        });

        futures.add(combined);
      }

      // Wait for all tasks to complete
      CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(10, TimeUnit.MINUTES);

      log.info("Phase 2 complete: extracted detailed fields for {} statements", lightweightList.size());

      // Phase 3: Merge lightweight and detailed results
      List<SqlStatementInfo> result = new ArrayList<>();

      for (int i = 0; i < lightweightList.size(); i++) {
        LightweightSqlMetadata lightweight = lightweightList.get(i);
        DetailedFieldsResult detailed = futures.get(i).get();

        String entityName = lightweight.getEntityName();

        // Parse detailed fields
        HashSet<String> columns = parseColumnList(detailed.columns.get(entityName));
        HashSet<String> referencedColumns = parseColumnList(detailed.referencedColumns.get(entityName));
        String sqlText = parseSqlText(detailed.sqlText.get(entityName));
        HashSet<ReferencedObject> referencedObjects = parseReferencedObjects(detailed.referencedObjects.get(entityName));

        SqlStatementInfo info = SqlStatementInfo.builder()
          .entityType(lightweight.getEntityType())
          .entityName(lightweight.getEntityName())
          .operation(lightweight.getOperation())
          .schema(lightweight.getSchema())
          .columns(columns)
          .referencedColumns(referencedColumns)
          .sqlText(sqlText)
          .referencedObjects(referencedObjects)
          .build();

        result.add(info);
      }

      log.info("Chunked parsing successful: {} statements extracted", result.size());
      return result;

    } catch (Exception e) {
      log.error("Chunked parsing failed for file {}: {}", path.getFileName(), e.getMessage(), e);
      throw new RuntimeException("Chunked parsing failed: " + e.getMessage(), e);
    } finally {
      executor.shutdown();
    }
  }

  /**
   * Extract a single detailed field for a specific entityName.
   *
   * @param fileString SQL file content
   * @param entityName entity name to extract field for
   * @param fieldType  field type (columns, referencedColumns, sqlText, referencedObjects)
   * @return map of entityName -> field value
   */
  private Map<String, JsonElement> extractDetailedField(String fileString, String entityName, String fieldType) {
    try {
      String systemPrompt;
      String userPrompt;

      switch (fieldType) {
        case "columns":
          systemPrompt = promptConfiguration.getChunkedColumnsAnalysis().getSystem();
          userPrompt = promptConfiguration.getChunkedColumnsAnalysis().getUser();
          break;
        case "referencedColumns":
          systemPrompt = promptConfiguration.getChunkedReferencedColumnsAnalysis().getSystem();
          userPrompt = promptConfiguration.getChunkedReferencedColumnsAnalysis().getUser();
          break;
        case "sqlText":
          systemPrompt = promptConfiguration.getChunkedSqlTextAnalysis().getSystem();
          userPrompt = promptConfiguration.getChunkedSqlTextAnalysis().getUser();
          break;
        case "referencedObjects":
          systemPrompt = promptConfiguration.getChunkedReferencedObjectsAnalysis().getSystem();
          userPrompt = promptConfiguration.getChunkedReferencedObjectsAnalysis().getUser();
          break;
        default:
          throw new IllegalArgumentException("Unknown field type: " + fieldType);
      }

      userPrompt = userPrompt
        .replace("{plSql_sql_file_content}", fileString)
        .replace("{entityName}", entityName);

      ChatCompletionResult<Map<String, JsonElement>> result = openAiProvider.chatWithRetry(
        systemPrompt, userPrompt,
        sqlParserProperties.isChunkedRetryOnFailure() ? 3 : 1,
        0.1, 0.0, 0.0, 0.9, 8000,
        detailedFieldParser);

      if (result.getParsedResult() == null || result.getParsedResult().isEmpty()) {
        log.warn("Empty result for {} field of entity {}", fieldType, entityName);
        return new HashMap<>();
      }

      return result.getParsedResult();
    } catch (Exception e) {
      log.error("Failed to extract {} for entity {}: {}", fieldType, entityName, e.getMessage());
      if (sqlParserProperties.isChunkedRetryOnFailure()) {
        throw new RuntimeException("Failed to extract " + fieldType + " for " + entityName, e);
      }
      return new HashMap<>();
    }
  }

  /**
   * Helper class to hold detailed field results for a statement.
   */
  private static class DetailedFieldsResult {
    final String entityName;
    final Map<String, JsonElement> columns;
    final Map<String, JsonElement> referencedColumns;
    final Map<String, JsonElement> sqlText;
    final Map<String, JsonElement> referencedObjects;

    DetailedFieldsResult(String entityName, Map<String, JsonElement> columns,
                         Map<String, JsonElement> referencedColumns,
                         Map<String, JsonElement> sqlText,
                         Map<String, JsonElement> referencedObjects) {
      this.entityName = entityName;
      this.columns = columns;
      this.referencedColumns = referencedColumns;
      this.sqlText = sqlText;
      this.referencedObjects = referencedObjects;
    }
  }

  /**
   * Parse column list from JSON element.
   */
  private HashSet<String> parseColumnList(JsonElement element) {
    if (element == null || element.isJsonNull()) {
      return new HashSet<>();
    }
    if (element.isJsonArray()) {
      return gson.fromJson(element, new TypeToken<HashSet<String>>() {
      }.getType());
    }
    return new HashSet<>();
  }

  /**
   * Parse SQL text from JSON element.
   */
  private String parseSqlText(JsonElement element) {
    if (element == null || element.isJsonNull()) {
      return "";
    }
    if (element.isJsonPrimitive()) {
      return element.getAsString();
    }
    return "";
  }

  /**
   * Parse referenced objects from JSON element.
   */
  private HashSet<ReferencedObject> parseReferencedObjects(JsonElement element) {
    if (element == null || element.isJsonNull()) {
      return new HashSet<>();
    }
    if (element.isJsonArray()) {
      return gson.fromJson(element, new TypeToken<HashSet<ReferencedObject>>() {
      }.getType());
    }
    return new HashSet<>();
  }

  private String buildBusinessDescription(SqlStatementInfo info) {
    String sqlData = SqlMetaDataUtility.generateMetaDataString(info);
    String USER_PROMPT = promptConfiguration.getBusinessDescription().getUser().replace("{plSql_sql_file_content}", sqlData);

    String businessDescription = "Not able to generate business description.";
    try {
      ChatCompletionResult<String> result = openAiProvider.chatWithRetry(
        promptConfiguration.getBusinessDescription().getSystem(),
        USER_PROMPT,
        3, 0.2, 0.0, 0.0, 0.9, 200,
        (response) -> response);
      businessDescription = result.getParsedResult();
    } catch (Exception e) {
      log.error("Error generating business description: {}", e.getMessage());
    }

    return businessDescription;
  }

  /**
   * Update batch job progress.
   * Updates the job entity with current progress metrics.
   *
   * @param jobId           the job ID
   * @param totalFiles      total number of files
   * @param processedFiles  number of processed files
   * @param successfulFiles number of successful files
   * @param failedFiles     number of failed files
   */
  @Transactional
  private void updateJobProgress(String jobId, Integer totalFiles, Integer processedFiles,
                                 Integer successfulFiles, Integer failedFiles) {
    batchJobRepository.findByJobId(jobId).ifPresent(job -> {
      job.setTotalFiles(totalFiles);
      job.setProcessedFiles(processedFiles);
      job.setSuccessfulFiles(successfulFiles);
      job.setFailedFiles(failedFiles);
      batchJobRepository.save(job);
      log.debug("Updated job {} progress: {}/{} files processed ({} successful, {} failed)",
        jobId, processedFiles, totalFiles, successfulFiles, failedFiles);
    });
  }
}
