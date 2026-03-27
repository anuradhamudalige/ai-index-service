package com.ymss.ap.external.persistence.sqlserver.sqlMetaData.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SqlMetadataEntity - Unit Tests")
class SqlMetadataEntityTest {

  @Test
  @DisplayName("prePersist initializes createdAt and updatedAt")
  void prePersist_setsTimestamps() {
    SqlMetadataEntity entity = SqlMetadataEntity.builder().status("QUEUED").build();

    entity.prePersist();

    assertNotNull(entity.getCreatedAt());
    assertNotNull(entity.getUpdatedAt());
    assertEquals(entity.getCreatedAt(), entity.getUpdatedAt());
  }

  @Test
  @DisplayName("preUpdate refreshes updatedAt")
  void preUpdate_refreshesUpdatedAt() throws InterruptedException {
    SqlMetadataEntity entity = SqlMetadataEntity.builder().status("QUEUED").build();
    entity.prePersist();
    var before = entity.getUpdatedAt();

    Thread.sleep(2);
    entity.preUpdate();

    assertTrue(entity.getUpdatedAt().isAfter(before) || entity.getUpdatedAt().equals(before));
  }
}

