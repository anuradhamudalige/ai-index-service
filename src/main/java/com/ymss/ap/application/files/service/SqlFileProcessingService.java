package com.ymss.ap.application.files.service;

public interface SqlFileProcessingService {
  /**
   * Process SQL files as part of an async batch job.
   *
   * @param jobId the batch job ID for progress tracking
   */
  void processSqlFiles(String jobId);

  /**
   * Retry processing of files that previously failed with ERROR status.
   * Only retries files where retry_count is less than maxRetries threshold.
   */
  void retryFailedFiles();
}


