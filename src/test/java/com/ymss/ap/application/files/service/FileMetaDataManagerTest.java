package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.external.persistence.FileMetaDataRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileMetaDataManager - Unit Tests")
class FileMetaDataManagerTest {

  @Mock
  private FileMetaDataRepository fileMetaDataRepository;

  @InjectMocks
  private FileMetaDataManager fileMetaDataManager;

  @Test
  @DisplayName("findById delegates to repository")
  void findById_delegatesToRepository() {
    FileMetaData fileMetaData = FileMetaData.builder().id(10L).fileName("a.sql").build();
    when(fileMetaDataRepository.findById(10L)).thenReturn(Optional.of(fileMetaData));

    Optional<FileMetaData> result = fileMetaDataManager.findById(10L);

    assertTrue(result.isPresent());
    assertEquals("a.sql", result.get().getFileName());
    verify(fileMetaDataRepository).findById(10L);
  }

  @Test
  @DisplayName("findById returns empty when repository has no row")
  void findById_whenMissing_returnsEmpty() {
    when(fileMetaDataRepository.findById(55L)).thenReturn(Optional.empty());

    Optional<FileMetaData> result = fileMetaDataManager.findById(55L);

    assertTrue(result.isEmpty());
  }
}

