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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("BatchJobExecutor - Unit Tests")
class BatchJobExecutorTest {

  @Mock
  private SqlFileProcessingManager sqlFileProcessingManager;

  @Mock
  private BatchJobRepository batchJobRepository;

  @InjectMocks
  private BatchJobExecutor batchJobExecutor;

  @Test
  @DisplayName("executeAsync marks job processing and completed on success")
  void executeAsync_whenSuccessful_marksCompleted() {
    BatchJobEntity entity = BatchJobEntity.builder().jobId("job-1").status(BatchJobStatus.QUEUED).build();
    when(batchJobRepository.findByJobId("job-1")).thenReturn(Optional.of(entity));

    batchJobExecutor.executeAsync("job-1");

    verify(sqlFileProcessingManager).processSqlFiles("job-1");
    verify(batchJobRepository, times(2)).save(entity);
    assertEquals(BatchJobStatus.COMPLETED, entity.getStatus());
    assertNotNull(entity.getStartedAt());
    assertNotNull(entity.getCompletedAt());
  }

  @Test
  @DisplayName("executeAsync marks job failed and truncates large error message")
  void executeAsync_whenFailed_marksFailedWithTruncatedError() {
    BatchJobEntity entity = BatchJobEntity.builder().jobId("job-2").status(BatchJobStatus.QUEUED).build();
    when(batchJobRepository.findByJobId("job-2")).thenReturn(Optional.of(entity));

    String longError = "x".repeat(3000);
    doThrow(new RuntimeException(longError)).when(sqlFileProcessingManager).processSqlFiles("job-2");

    batchJobExecutor.executeAsync("job-2");

    ArgumentCaptor<BatchJobEntity> saveCaptor = ArgumentCaptor.forClass(BatchJobEntity.class);
    verify(batchJobRepository, atLeastOnce()).save(saveCaptor.capture());

    assertEquals(BatchJobStatus.FAILED, entity.getStatus());
    assertNotNull(entity.getCompletedAt());
    assertNotNull(entity.getErrorMessage());
    assertEquals(2000, entity.getErrorMessage().length());
  }

  @Test
  @DisplayName("executeAsync handles unknown job id gracefully")
  void executeAsync_whenJobMissing_doesNotSave() {
    when(batchJobRepository.findByJobId("missing")).thenReturn(Optional.empty());

    batchJobExecutor.executeAsync("missing");

    verify(sqlFileProcessingManager).processSqlFiles("missing");
    verify(batchJobRepository, never()).save(any());
  }
}

