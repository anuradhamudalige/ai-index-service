package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.model.BatchJobStatus;
import com.ymss.ap.external.persistence.sqlserver.batchJob.entity.BatchJobEntity;
import com.ymss.ap.external.persistence.sqlserver.batchJob.repository.BatchJobRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BatchJobService - Unit Tests")
class BatchJobServiceTest {

  @Mock
  private BatchJobRepository batchJobRepository;

  @Mock
  private BatchJobExecutor batchJobExecutor;

  @InjectMocks
  private BatchJobService batchJobService;

  @Test
  @DisplayName("submitJob creates queued job and triggers async execution")
  void submitJob_createsQueuedJobAndTriggersAsyncExecution() {
    String jobId = batchJobService.submitJob();

    assertNotNull(jobId);

    ArgumentCaptor<BatchJobEntity> captor = ArgumentCaptor.forClass(BatchJobEntity.class);
    verify(batchJobRepository).save(captor.capture());
    BatchJobEntity saved = captor.getValue();

    assertEquals(jobId, saved.getJobId());
    assertEquals(BatchJobStatus.QUEUED, saved.getStatus());
    assertNotNull(saved.getCreatedAt());

    verify(batchJobExecutor).executeAsync(jobId);
  }

  @Test
  @DisplayName("getJobStatus returns entity when present")
  void getJobStatus_whenPresent_returnsEntity() {
    BatchJobEntity entity = BatchJobEntity.builder().jobId("job-1").build();
    when(batchJobRepository.findByJobId("job-1")).thenReturn(Optional.of(entity));

    BatchJobEntity result = batchJobService.getJobStatus("job-1");

    assertSame(entity, result);
  }

  @Test
  @DisplayName("getJobStatus returns null when absent")
  void getJobStatus_whenAbsent_returnsNull() {
    when(batchJobRepository.findByJobId("missing")).thenReturn(Optional.empty());

    BatchJobEntity result = batchJobService.getJobStatus("missing");

    assertNull(result);
  }

  @Test
  @DisplayName("updateJobProgress updates counters when job exists")
  void updateJobProgress_whenPresent_updatesAndSaves() {
    BatchJobEntity entity = BatchJobEntity.builder().jobId("job-1").build();
    when(batchJobRepository.findByJobId("job-1")).thenReturn(Optional.of(entity));

    batchJobService.updateJobProgress("job-1", 10, 7, 6, 1);

    assertEquals(10, entity.getTotalFiles());
    assertEquals(7, entity.getProcessedFiles());
    assertEquals(6, entity.getSuccessfulFiles());
    assertEquals(1, entity.getFailedFiles());
    verify(batchJobRepository).save(entity);
  }

  @Test
  @DisplayName("updateJobProgress does nothing when job is missing")
  void updateJobProgress_whenAbsent_doesNothing() {
    when(batchJobRepository.findByJobId("missing")).thenReturn(Optional.empty());

    batchJobService.updateJobProgress("missing", 1, 1, 1, 0);

    verify(batchJobRepository, never()).save(any());
  }

  @Test
  @DisplayName("cancelJob returns false when missing")
  void cancelJob_whenMissing_returnsFalse() {
    when(batchJobRepository.findByJobId("missing")).thenReturn(Optional.empty());

    boolean cancelled = batchJobService.cancelJob("missing");

    assertFalse(cancelled);
    verify(batchJobRepository, never()).save(any());
  }

  @Test
  @DisplayName("cancelJob returns false for terminal state")
  void cancelJob_whenAlreadyTerminal_returnsFalse() {
    BatchJobEntity entity = BatchJobEntity.builder().jobId("job-1").status(BatchJobStatus.COMPLETED).build();
    when(batchJobRepository.findByJobId("job-1")).thenReturn(Optional.of(entity));

    boolean cancelled = batchJobService.cancelJob("job-1");

    assertFalse(cancelled);
    verify(batchJobRepository, never()).save(any());
  }

  @Test
  @DisplayName("cancelJob marks job cancelled when active")
  void cancelJob_whenActive_marksCancelled() {
    BatchJobEntity entity = BatchJobEntity.builder().jobId("job-1").status(BatchJobStatus.PROCESSING).build();
    when(batchJobRepository.findByJobId("job-1")).thenReturn(Optional.of(entity));

    boolean cancelled = batchJobService.cancelJob("job-1");

    assertTrue(cancelled);
    assertEquals(BatchJobStatus.CANCELLED, entity.getStatus());
    assertNotNull(entity.getCompletedAt());
    verify(batchJobRepository).save(entity);
  }
}

