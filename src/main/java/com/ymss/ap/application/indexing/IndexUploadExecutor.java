package com.ymss.ap.application.indexing;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Separate component for async index upload execution.
 * Must be separate from IndexUploadManager to ensure @Async works properly via Spring AOP proxy.
 * Uses @Lazy injection to break circular dependency with IndexUploadManager.
 */
@Slf4j
@Component
public class IndexUploadExecutor {

  private final IndexUploadManager indexUploadManager;

  /**
   * Constructor with @Lazy injection to break circular dependency.
   * IndexUploadManager injects IndexUploadExecutor, and IndexUploadExecutor injects IndexUploadManager.
   *
   * @Lazy prevents circular dependency during bean initialization.
   */
  public IndexUploadExecutor(@Lazy IndexUploadManager indexUploadManager) {
    this.indexUploadManager = indexUploadManager;
  }

  /**
   * Execute index upload job asynchronously in background thread pool.
   * This method MUST be in a separate bean from the caller for @Async to work.
   *
   * @param jobId     the job ID to process
   * @param indexName the name of the Azure AI Search index to upload to
   */
  @Async("batchJobTaskExecutor")
  public void executeAsync(String jobId, String indexName) {
    log.info("Starting async index upload execution for job: {}, index: {} in thread: {}",
      jobId, indexName, Thread.currentThread().getName());

    try {
      // Execute the index upload process
      indexUploadManager.executeIndexUpload(jobId, indexName);
      log.info("Index upload job {} completed successfully for index '{}'", jobId, indexName);

    } catch (Exception e) {
      log.error("Index upload job {} failed for index '{}' with error: {}",
        jobId, indexName, e.getMessage(), e);
      // Exception is handled in executeIndexUpload method which updates job status
    }
  }
}
