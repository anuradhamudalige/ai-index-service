package com.ymss.ap.external.persistence.sqlserver.batchJob.entity;

import com.ymss.ap.application.files.model.BatchJobStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BatchJobEntity - Unit Tests")
class BatchJobEntityTest {

  @Test
  @DisplayName("onCreate initializes defaults")
  void onCreate_initializesDefaults() {
    BatchJobEntity entity = BatchJobEntity.builder().build();

    entity.onCreate();

    assertNotNull(entity.getCreatedAt());
    assertEquals(BatchJobStatus.QUEUED, entity.getStatus());
  }

  @Test
  @DisplayName("getProgress handles nulls and computes ratio")
  void getProgress_handlesNullsAndComputes() {
    BatchJobEntity entity = BatchJobEntity.builder().totalFiles(10).processedFiles(4).build();

    assertEquals(40.0, entity.getProgress());

    entity.setTotalFiles(0);
    assertEquals(0.0, entity.getProgress());

    entity.setTotalFiles(10);
    entity.setProcessedFiles(null);
    assertEquals(0.0, entity.getProgress());
  }

  @Test
  @DisplayName("getDurationSeconds returns null before start and elapsed when started")
  void getDurationSeconds_behavesCorrectly() {
    BatchJobEntity entity = BatchJobEntity.builder().build();
    assertNull(entity.getDurationSeconds());

    LocalDateTime start = LocalDateTime.now().minusSeconds(5);
    entity.setStartedAt(start);
    entity.setCompletedAt(start.plusSeconds(3));

    assertEquals(3L, entity.getDurationSeconds());
  }
}

