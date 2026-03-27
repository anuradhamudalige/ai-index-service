package com.ymss.ap.application.indexing;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("IndexUploadExecutor - Unit Tests")
class IndexUploadExecutorTest {

  @Mock
  private IndexUploadManager indexUploadManager;

  @InjectMocks
  private IndexUploadExecutor indexUploadExecutor;

  @Test
  @DisplayName("executeAsync delegates to manager")
  void executeAsync_whenSuccessful_delegatesToManager() {
    indexUploadExecutor.executeAsync("job-1", "ai-index");

    verify(indexUploadManager).executeIndexUpload("job-1", "ai-index");
  }

  @Test
  @DisplayName("executeAsync swallows exception after manager failure")
  void executeAsync_whenManagerThrows_doesNotRethrow() {
    doThrow(new RuntimeException("boom")).when(indexUploadManager).executeIndexUpload("job-2", "ai-index");

    assertDoesNotThrow(() -> indexUploadExecutor.executeAsync("job-2", "ai-index"));
    verify(indexUploadManager).executeIndexUpload("job-2", "ai-index");
  }
}

