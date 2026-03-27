package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.configuration.FileSnapshotProperties;
import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.application.files.util.FileUtility;
import com.ymss.ap.external.persistence.FileMetaDataRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileSnapshotManager - Unit Tests")
class FileSnapshotManagerTest {

  @TempDir
  Path tempDir;
  @Mock
  private FileSnapshotProperties properties;
  @Mock
  private FileMetaDataRepository repository;
  @InjectMocks
  private FileSnapshotManager fileSnapshotManager;

  @Test
  @DisplayName("runner exits when snapshot is disabled")
  void fileSnapshotRunner_whenDisabled_exitsWithoutRepositoryAccess() throws Exception {
    when(properties.isEnabled()).thenReturn(false);

    ApplicationRunner runner = fileSnapshotManager.fileSnapshotRunner();
    runner.run(new DefaultApplicationArguments(new String[]{}));

    verifyNoInteractions(repository);
  }

  @Test
  @DisplayName("runner adds new files, updates changed files and marks deleted files")
  void fileSnapshotRunner_whenEnabled_appliesExpectedBatchOperations() throws Exception {
    Path unchangedPath = tempDir.resolve("unchanged.sql");
    Path changedPath = tempDir.resolve("changed.sql");
    Path newPath = tempDir.resolve("new.sql");
    Path ignoredPath = tempDir.resolve("ignored.txt");

    Files.writeString(unchangedPath, "select 1 from dual;");
    Files.writeString(changedPath, "select * from emp;");
    Files.writeString(newPath, "insert into emp values (1);");
    Files.writeString(ignoredPath, "not sql");

    FileMetaData unchangedDb = FileMetaData.builder()
      .id(1L)
      .filePath(unchangedPath.toAbsolutePath().toString())
      .status("init")
      .checksum(FileUtility.computeChecksum(unchangedPath))
      .size(Files.size(unchangedPath))
      .lastModified(Instant.now())
      .retryCount(0)
      .build();

    FileMetaData changedDb = FileMetaData.builder()
      .id(2L)
      .filePath(changedPath.toAbsolutePath().toString())
      .status("error")
      .checksum("old-checksum")
      .size(100)
      .lastModified(Instant.now().minusSeconds(3600))
      .retryCount(2)
      .errorMessage("previous error")
      .build();

    FileMetaData deletedDb = FileMetaData.builder()
      .id(3L)
      .filePath(tempDir.resolve("deleted.sql").toAbsolutePath().toString())
      .status("init")
      .checksum("checksum")
      .size(10)
      .lastModified(Instant.now())
      .retryCount(0)
      .build();

    when(properties.isEnabled()).thenReturn(true);
    when(properties.getLocations()).thenReturn(List.of(tempDir.toString()));
    when(properties.getExtensions()).thenReturn(List.of("sql"));
    when(repository.findAll()).thenReturn(List.of(unchangedDb, changedDb, deletedDb));

    ApplicationRunner runner = fileSnapshotManager.fileSnapshotRunner();
    runner.run(new DefaultApplicationArguments(new String[]{}));

    ArgumentCaptor<List<FileMetaData>> saveAllCaptor = ArgumentCaptor.forClass(List.class);
    verify(repository, times(2)).saveAll(saveAllCaptor.capture());

    List<List<FileMetaData>> allSaves = saveAllCaptor.getAllValues();
    List<FileMetaData> combined = new ArrayList<>();
    allSaves.forEach(combined::addAll);

    FileMetaData added = combined.stream()
      .filter(f -> newPath.toAbsolutePath().toString().equals(f.getFilePath()))
      .findFirst()
      .orElseThrow();
    assertEquals("init", added.getStatus());
    assertEquals(0, added.getRetryCount());

    assertEquals("updated", changedDb.getStatus());
    assertEquals(0, changedDb.getRetryCount());
    assertNull(changedDb.getErrorMessage());
    assertEquals(FileUtility.computeChecksum(changedPath), changedDb.getChecksum());

    assertEquals("deleted", deletedDb.getStatus());

    boolean savedIgnoredFile = combined.stream()
      .anyMatch(f -> ignoredPath.toAbsolutePath().toString().equals(f.getFilePath()));
    assertFalse(savedIgnoredFile);
  }
}

