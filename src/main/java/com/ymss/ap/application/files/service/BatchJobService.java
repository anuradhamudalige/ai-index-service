package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.model.BatchJobStatus;
import com.ymss.ap.external.persistence.sqlserver.batchJob.entity.BatchJobEntity;
import com.ymss.ap.external.persistence.sqlserver.batchJob.repository.BatchJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Service for managing asynchronous batch job processing.
 * Handles job creation and status tracking.
 * Actual async execution is delegated to BatchJobExecutor (separate bean).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BatchJobService {

  private final BatchJobRepository batchJobRepository;
  private final BatchJobExecutor batchJobExecutor;

  /**
   * Submit a new SQL file processing job.
   * Returns immediately with a job ID while processing happens in background.
   *
   * @return the unique job ID
   */
  @Transactional
  public String submitJob() {
    String jobId = UUID.randomUUID().toString();

    BatchJobEntity job = BatchJobEntity.builder()
      .jobId(jobId)
      .status(BatchJobStatus.QUEUED)
      .createdAt(LocalDateTime.now())
      .build();

    batchJobRepository.save(job);
    log.info("Created batch job with ID: {}", jobId);

    // Trigger async processing via separate executor bean
    // This MUST be called on a different bean for @Async to work
    batchJobExecutor.executeAsync(jobId);
    log.info("Submitted job {} for async execution", jobId);

    return jobId;
  }

  /**
   * Get the current status of a batch job.
   *
   * @param jobId the job ID
   * @return the batch job, or null if not found
   */
  @Transactional(readOnly = true)
  public BatchJobEntity getJobStatus(String jobId) {
    return batchJobRepository.findByJobId(jobId).orElse(null);
  }

  /**
   * Update batch job progress.
   * Called by SqlFileProcessingManager during processing.
   *
   * @param jobId           the job ID
   * @param totalFiles      total number of files
   * @param processedFiles  number of processed files
   * @param successfulFiles number of successful files
   * @param failedFiles     number of failed files
   */
  @Transactional
  public void updateJobProgress(String jobId, Integer totalFiles, Integer processedFiles,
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

  /**
   * Cancel a running batch job.
   *
   * @param jobId the job ID
   * @return true if cancelled, false if not found or already completed
   */
  @Transactional
  public boolean cancelJob(String jobId) {
    return batchJobRepository.findByJobId(jobId).map(job -> {
      if (job.getStatus() == BatchJobStatus.COMPLETED || job.getStatus() == BatchJobStatus.FAILED) {
        log.warn("Cannot cancel job {} - already in terminal state: {}", jobId, job.getStatus());
        return false;
      }
      job.setStatus(BatchJobStatus.CANCELLED);
      job.setCompletedAt(LocalDateTime.now());
      batchJobRepository.save(job);
      log.info("Cancelled job {}", jobId);
      return true;
    }).orElse(false);
  }
}
