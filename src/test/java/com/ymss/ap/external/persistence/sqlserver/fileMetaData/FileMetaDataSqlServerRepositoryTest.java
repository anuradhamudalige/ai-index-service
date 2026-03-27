package com.ymss.ap.external.persistence.sqlserver.fileMetaData;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.external.persistence.sqlserver.fileMetaData.entity.FileMetadataEntity;
import com.ymss.ap.external.persistence.sqlserver.fileMetaData.repository.FileMetadataJdbcRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileMetaDataSqlServerRepository - Unit Tests")
class FileMetaDataSqlServerRepositoryTest {

  @Mock
  private FileMetadataJdbcRepository jdbcRepository;

  @Test
  @DisplayName("findById maps entity to domain model")
  void findById_mapsEntity() {
    FileMetadataEntity entity = FileMetadataEntity.builder()
      .id(1L)
      .fileName("f.sql")
      .extension("sql")
      .filePath("/tmp/f.sql")
      .status("QUEUED")
      .size(12L)
      .lastModified(Instant.now())
      .checksum("abc")
      .retryCount(0)
      .build();

    when(jdbcRepository.findById(1L)).thenReturn(Optional.of(entity));

    FileMetaDataSqlServerRepository repository = new FileMetaDataSqlServerRepository(jdbcRepository);
    Optional<FileMetaData> result = repository.findById(1L);

    assertTrue(result.isPresent());
    assertEquals("f.sql", result.get().getFileName());
  }

  @Test
  @DisplayName("saveAll maps and delegates to jdbc repository")
  void saveAll_mapsAndDelegates() {
    FileMetaData model = FileMetaData.builder()
      .fileName("f.sql")
      .extension("sql")
      .filePath("/tmp/f.sql")
      .status("QUEUED")
      .size(12L)
      .lastModified(Instant.now())
      .checksum("abc")
      .retryCount(0)
      .build();

    FileMetaDataSqlServerRepository repository = new FileMetaDataSqlServerRepository(jdbcRepository);
    repository.saveAll(List.of(model));

    verify(jdbcRepository).saveAll(anyList());
  }

  @Test
  @DisplayName("findAll and findByStatusNotIn map list responses")
  void findAllAndFindByStatusNotIn_mapLists() {
    FileMetadataEntity entity = FileMetadataEntity.builder()
      .id(1L)
      .fileName("f.sql")
      .extension("sql")
      .filePath("/tmp/f.sql")
      .status("QUEUED")
      .size(12L)
      .lastModified(Instant.now())
      .checksum("abc")
      .retryCount(0)
      .build();

    when(jdbcRepository.findAll()).thenReturn(List.of(entity));
    when(jdbcRepository.findByStatusNotIn(List.of("COMPLETED"))).thenReturn(List.of(entity));

    FileMetaDataSqlServerRepository repository = new FileMetaDataSqlServerRepository(jdbcRepository);

    assertEquals(1, repository.findAll().size());
    assertEquals(1, repository.findByStatusNotIn(List.of("COMPLETED")).size());
  }

  @Test
  @DisplayName("updateStatus and updateStatusAndError only save when record exists")
  void updateMethods_saveOnlyWhenPresent() {
    FileMetadataEntity entity = FileMetadataEntity.builder().id(11L).status("QUEUED").build();
    when(jdbcRepository.findById(11L)).thenReturn(Optional.of(entity));
    when(jdbcRepository.findById(22L)).thenReturn(Optional.empty());

    FileMetaDataSqlServerRepository repository = new FileMetaDataSqlServerRepository(jdbcRepository);

    repository.updateStatus(11L, "COMPLETED");
    repository.updateStatusAndError(11L, "ERROR", "boom", 2);
    repository.updateStatus(22L, "COMPLETED");

    assertEquals("ERROR", entity.getStatus());
    assertEquals("boom", entity.getErrorMessage());
    assertEquals(2, entity.getRetryCount());
    verify(jdbcRepository, times(2)).save(any(FileMetadataEntity.class));
  }

  @Test
  @DisplayName("findByStatusAndRetryCountLessThan maps results")
  void findByStatusAndRetryCountLessThan_mapsResults() {
    FileMetadataEntity entity = FileMetadataEntity.builder()
      .id(3L)
      .fileName("r.sql")
      .extension("sql")
      .filePath("/tmp/r.sql")
      .status("ERROR")
      .size(1L)
      .lastModified(Instant.now())
      .checksum("hash")
      .retryCount(1)
      .build();

    when(jdbcRepository.findByStatusAndRetryCountLessThan("ERROR", 3)).thenReturn(List.of(entity));

    FileMetaDataSqlServerRepository repository = new FileMetaDataSqlServerRepository(jdbcRepository);
    List<FileMetaData> result = repository.findByStatusAndRetryCountLessThan("ERROR", 3);

    assertEquals(1, result.size());
    assertEquals("r.sql", result.getFirst().getFileName());
  }
}

