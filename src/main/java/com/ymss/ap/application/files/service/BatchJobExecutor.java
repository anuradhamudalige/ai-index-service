package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.model.BatchJobStatus;
import com.ymss.ap.external.persistence.sqlserver.batchJob.repository.BatchJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Separate component for async batch job execution.
 * Must be separate from BatchJobService to ensure @Async works properly.
 * Updates job status directly to avoid circular dependency.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BatchJobExecutor {

  private final SqlFileProcessingManager sqlFileProcessingManager;
  private final BatchJobRepository batchJobRepository;

  /**
   * Execute batch job asynchronously in background thread pool.
   * This method MUST be in a separate bean from the caller for @Async to work.
   *
   * @param jobId the job ID to process
   */
  @Async("batchJobTaskExecutor")
  public void executeAsync(String jobId) {
    log.info("Starting async batch job execution for job: {} in thread: {}",
      jobId, Thread.currentThread().getName());

    try {
      // Update job status to PROCESSING
      updateJobStatus(jobId, BatchJobStatus.PROCESSING, null, LocalDateTime.now());

      // Execute the batch processing
      sqlFileProcessingManager.processSqlFiles(jobId);

      // Mark job as completed
      updateJobStatus(jobId, BatchJobStatus.COMPLETED, null, null);
      log.info("Batch job {} completed successfully", jobId);

    } catch (Exception e) {
      log.error("Batch job {} failed with error: {}", jobId, e.getMessage(), e);
      String errorMessage = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
      updateJobStatus(jobId, BatchJobStatus.FAILED, errorMessage, null);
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
  private void updateJobStatus(String jobId, BatchJobStatus status, String errorMessage, LocalDateTime startedAt) {
    batchJobRepository.findByJobId(jobId).ifPresent(job -> {
      job.setStatus(status);
      if (errorMessage != null) {
        job.setErrorMessage(errorMessage.length() > 2000 ? errorMessage.substring(0, 2000) : errorMessage);
      }
      if (startedAt != null) {
        job.setStartedAt(startedAt);
      }
      if (status == BatchJobStatus.COMPLETED || status == BatchJobStatus.FAILED || status == BatchJobStatus.CANCELLED) {
        job.setCompletedAt(LocalDateTime.now());
      }
      batchJobRepository.save(job);
      log.info("Updated job {} status to {}", jobId, status);
    });
  }
}
