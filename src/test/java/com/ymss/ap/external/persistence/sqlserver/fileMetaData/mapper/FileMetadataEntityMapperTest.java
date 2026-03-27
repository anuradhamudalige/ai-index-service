package com.ymss.ap.external.persistence.sqlserver.fileMetaData.mapper;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.external.persistence.sqlserver.fileMetaData.entity.FileMetadataEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("FileMetadataEntityMapper - Unit Tests")
class FileMetadataEntityMapperTest {

  @Test
  @DisplayName("toEntity and from keep field values")
  void toEntityAndFrom_roundTrip() {
    FileMetaData model = FileMetaData.builder()
      .id(7L)
      .fileName("a.sql")
      .extension("sql")
      .filePath("/tmp/a.sql")
      .status("QUEUED")
      .size(123L)
      .lastModified(Instant.parse("2025-01-01T00:00:00Z"))
      .checksum("checksum")
      .retryCount(1)
      .errorMessage("none")
      .build();

    FileMetadataEntity entity = FileMetadataEntityMapper.INSTANCE.toEntity(model);
    FileMetaData mappedBack = FileMetadataEntityMapper.INSTANCE.from(entity);

    assertEquals(model.getId(), mappedBack.getId());
    assertEquals(model.getFileName(), mappedBack.getFileName());
    assertEquals(model.getChecksum(), mappedBack.getChecksum());
    assertEquals(model.getRetryCount(), mappedBack.getRetryCount());
  }
}

