package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.application.files.model.SqlMetaData;
import com.ymss.ap.external.persistence.FileMetaDataRepository;
import com.ymss.ap.external.persistence.SqlMetaDataRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SqlFileDataService - Unit Tests")
class SqlFileDataServiceTest {

  @Mock
  private FileMetaDataRepository fileMetaDataRepository;

  @Mock
  private SqlMetaDataRepository sqlMetaDataRepository;

  @InjectMocks
  private SqlFileDataService sqlFileDataService;

  @Test
  @DisplayName("fetchFilesToProcess delegates to repository with expected status list")
  void fetchFilesToProcess_delegatesToRepository() {
    List<FileMetaData> expected = List.of(FileMetaData.builder().id(1L).build());
    when(fileMetaDataRepository.findByStatusNotIn(anyList())).thenReturn(expected);

    List<FileMetaData> result = sqlFileDataService.fetchFilesToProcess();

    assertEquals(expected, result);
    verify(fileMetaDataRepository).findByStatusNotIn(anyList());
  }

  @Test
  @DisplayName("fetchFilesForRetry delegates to repository")
  void fetchFilesForRetry_delegatesToRepository() {
    List<FileMetaData> expected = List.of(FileMetaData.builder().id(2L).build());
    when(fileMetaDataRepository.findByStatusAndRetryCountLessThan("ERROR", 3)).thenReturn(expected);

    List<FileMetaData> result = sqlFileDataService.fetchFilesForRetry(3);

    assertEquals(expected, result);
    verify(fileMetaDataRepository).findByStatusAndRetryCountLessThan("ERROR", 3);
  }

  @Test
  @DisplayName("updateFilesForRetry delegates saveAll")
  void updateFilesForRetry_delegatesSaveAll() {
    List<FileMetaData> files = List.of(FileMetaData.builder().id(3L).build());

    sqlFileDataService.updateFilesForRetry(files);

    verify(fileMetaDataRepository).saveAll(files);
  }

  @Test
  @DisplayName("saveMetaData delegates to metadata repository")
  void saveMetaData_delegatesSaveAll() {
    List<SqlMetaData> metadata = List.of(SqlMetaData.builder().fileMetadataId(1L).build());

    sqlFileDataService.saveMetaData(metadata);

    verify(sqlMetaDataRepository).saveAll(metadata);
  }
}

