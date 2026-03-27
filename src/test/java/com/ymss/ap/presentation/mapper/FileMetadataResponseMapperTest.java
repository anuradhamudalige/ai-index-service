package com.ymss.ap.presentation.mapper;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.swagger.model.FileMetadataDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FileMetadataResponseMapper - Unit Tests")
class FileMetadataResponseMapperTest {

  @Test
  @DisplayName("from maps all fields and converts lastModified to UTC offset date time")
  void from_mapsFileMetadataToDto() {
    FileMetaData source = FileMetaData.builder()
      .id(10L)
      .fileName("demo.sql")
      .extension("sql")
      .filePath("/tmp/demo.sql")
      .status("QUEUED")
      .size(2048L)
      .checksum("sha-256")
      .lastModified(Instant.parse("2026-03-01T12:30:00Z"))
      .build();

    FileMetadataDto dto = FileMetadataResponseMapper.INSTANCE.from(source);

    assertNotNull(dto);
    assertEquals(10, dto.getId());
    assertEquals("demo.sql", dto.getFileName());
    assertEquals("sql", dto.getExtension());
    assertEquals("/tmp/demo.sql", dto.getFilePath());
    assertEquals("QUEUED", dto.getStatus());
    assertEquals(2048, dto.getSize());
    assertEquals("sha-256", dto.getChecksum());
    assertEquals(OffsetDateTime.parse("2026-03-01T12:30:00Z"), dto.getLastModified());
  }

  @Test
  @DisplayName("from returns null when source metadata is null")
  void from_whenSourceIsNull_returnsNull() {
    assertNull(FileMetadataResponseMapper.INSTANCE.from(null));
  }

  @Test
  @DisplayName("instantToOffsetDateTime returns null for null value")
  void instantToOffsetDateTime_whenNull_returnsNull() {
    assertNull(FileMetadataResponseMapper.instantToOffsetDateTime(null));
  }

  @Test
  @DisplayName("instantToOffsetDateTime converts instant to UTC")
  void instantToOffsetDateTime_whenValuePresent_returnsUtcOffsetDateTime() {
    OffsetDateTime value = FileMetadataResponseMapper.instantToOffsetDateTime(Instant.parse("2026-03-01T12:30:00Z"));

    assertEquals(OffsetDateTime.parse("2026-03-01T12:30:00Z"), value);
  }
}

