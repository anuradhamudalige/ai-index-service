package com.ymss.ap.application.files.service;

import com.google.gson.Gson;
import com.ymss.ap.application.core.model.ChatPromptDuet;
import com.ymss.ap.application.files.configuration.PromptConfiguration;
import com.ymss.ap.application.files.configuration.SqlParserProperties;
import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.application.files.model.ReferencedObject;
import com.ymss.ap.application.files.model.SqlMetaData;
import com.ymss.ap.application.files.model.SqlStatementInfo;
import com.ymss.ap.external.api.azure.openai.OpenAiProvider;
import com.ymss.ap.external.api.azure.openai.model.ChatCompletionResult;
import com.ymss.ap.external.persistence.FileMetaDataBatchRepository;
import com.ymss.ap.external.persistence.sqlserver.batchJob.entity.BatchJobEntity;
import com.ymss.ap.external.persistence.sqlserver.batchJob.repository.BatchJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SqlFileProcessingManager - Unit Tests")
class SqlFileProcessingManagerTest {

  @Mock
  private SqlFileDataService sqlFileDataService;

  @Mock
  private FileMetaDataBatchRepository fileMetaDataBatchRepository;

  @Mock
  private OpenAiProvider openAiProvider;

  @Mock
  private SqlMetaDataChatResponseParser parser;

  @Mock
  private LightweightSqlMetadataParser lightweightParser;

  @Mock
  private DetailedFieldParser detailedFieldParser;

  @Mock
  private BatchJobRepository batchJobRepository;

  private SqlParserProperties sqlParserProperties;
  private PromptConfiguration promptConfiguration;
  private SqlFileProcessingManager manager;

  @BeforeEach
  void setUp() {
    sqlParserProperties = new SqlParserProperties();
    sqlParserProperties.setBatchSize(10);
    sqlParserProperties.setMaxConcurrentThreads(1);
    sqlParserProperties.setDelayBetweenFilesMs(0);
    sqlParserProperties.setMaxRetries(3);
    sqlParserProperties.setChunkedRetryOnFailure(true);
    sqlParserProperties.setChunkedMaxParallelDetailCalls(4);

    promptConfiguration = new PromptConfiguration();
    promptConfiguration.setDatabaseAnalysis(new ChatPromptDuet("db-system", "Analyze: {plSql_sql_file_content}"));
    promptConfiguration.setBusinessDescription(new ChatPromptDuet("biz-system", "Describe: {plSql_sql_file_content}"));
    promptConfiguration.setChunkedLightweightAnalysis(new ChatPromptDuet("chunk-light-system", "{plSql_sql_file_content}"));
    promptConfiguration.setChunkedColumnsAnalysis(new ChatPromptDuet("chunk-col-system", "{entityName} {plSql_sql_file_content}"));
    promptConfiguration.setChunkedReferencedColumnsAnalysis(new ChatPromptDuet("chunk-ref-col-system", "{entityName} {plSql_sql_file_content}"));
    promptConfiguration.setChunkedSqlTextAnalysis(new ChatPromptDuet("chunk-sql-system", "{entityName} {plSql_sql_file_content}"));
    promptConfiguration.setChunkedReferencedObjectsAnalysis(new ChatPromptDuet("chunk-ref-obj-system", "{entityName} {plSql_sql_file_content}"));

    manager = new SqlFileProcessingManager(
      sqlFileDataService,
      fileMetaDataBatchRepository,
      sqlParserProperties,
      promptConfiguration,
      openAiProvider,
      parser,
      lightweightParser,
      detailedFieldParser,
      batchJobRepository,
      new Gson()
    );
  }

  @Test
  @DisplayName("processFile builds and saves metadata for successful parse")
  void processFile_whenSuccessful_savesMetadata(@TempDir Path tempDir) throws Exception {
    Path sqlFile = tempDir.resolve("a.sql");
    Files.writeString(sqlFile, "select * from emp;");

    FileMetaData file = FileMetaData.builder()
      .id(10L)
      .filePath(sqlFile.toString())
      .size(Files.size(sqlFile))
      .build();

    SqlStatementInfo statement = SqlStatementInfo.builder()
      .entityType("TABLE")
      .entityName("EMP")
      .operation("SELECT")
      .columns(new HashSet<>(List.of("ID", "NAME")))
      .referencedColumns(new HashSet<>(List.of("DEPTNO")))
      .referencedObjects(new HashSet<>(List.of(ReferencedObject.builder().name("EMP").type("TABLE").build())))
      .sqlText("select * from emp")
      .build();

    ChatCompletionResult<List<SqlStatementInfo>> parseResult = ChatCompletionResult.<List<SqlStatementInfo>>builder()
      .parsedResult(List.of(statement))
      .finishReason("stop")
      .build();

    ChatCompletionResult<String> descResult = ChatCompletionResult.<String>builder()
      .parsedResult("Employee query")
      .finishReason("stop")
      .build();

    doReturn(parseResult).when(openAiProvider)
      .chatWithRetry(anyString(), anyString(), anyInt(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), eq(32000), any());
    doReturn(descResult).when(openAiProvider)
      .chatWithRetry(anyString(), anyString(), anyInt(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), eq(200), any());

    FileProcessingResult result = manager.processFile(file);

    assertTrue(result.isSuccess());
    assertEquals(1, result.getMetadataCount());

    ArgumentCaptor<List<SqlMetaData>> metaCaptor = ArgumentCaptor.forClass(List.class);
    verify(sqlFileDataService).saveMetaData(metaCaptor.capture());
    List<SqlMetaData> saved = metaCaptor.getValue();
    assertEquals(1, saved.size());
    assertEquals(10L, saved.getFirst().getFileMetadataId());
    assertEquals("EMP", saved.getFirst().getEntityName());
    assertEquals("Employee query", saved.getFirst().getBusinessDescription());
  }

  @Test
  @DisplayName("processFile returns success with zero metadata when statements have empty sql text")
  void processFile_whenStatementsEmpty_skipsSave(@TempDir Path tempDir) throws Exception {
    Path sqlFile = tempDir.resolve("empty.sql");
    Files.writeString(sqlFile, "-- only comments");

    FileMetaData file = FileMetaData.builder()
      .id(11L)
      .filePath(sqlFile.toString())
      .size(Files.size(sqlFile))
      .build();

    SqlStatementInfo statement = SqlStatementInfo.builder()
      .entityName("EMP")
      .columns(new HashSet<>())
      .referencedColumns(new HashSet<>())
      .referencedObjects(new HashSet<>())
      .sqlText("   ")
      .build();

    ChatCompletionResult<List<SqlStatementInfo>> parseResult = ChatCompletionResult.<List<SqlStatementInfo>>builder()
      .parsedResult(List.of(statement))
      .finishReason("stop")
      .build();

    doReturn(parseResult).when(openAiProvider)
      .chatWithRetry(anyString(), anyString(), anyInt(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), eq(32000), any());

    FileProcessingResult result = manager.processFile(file);

    assertTrue(result.isSuccess());
    assertEquals(0, result.getMetadataCount());
    verify(sqlFileDataService, never()).saveMetaData(any());
  }

  @Test
  @DisplayName("processFile returns failure with truncated message on parsing exception")
  void processFile_whenException_returnsFailureWithTruncatedError(@TempDir Path tempDir) throws Exception {
    Path sqlFile = tempDir.resolve("bad.sql");
    Files.writeString(sqlFile, "select 1");

    FileMetaData file = FileMetaData.builder()
      .id(12L)
      .filePath(sqlFile.toString())
      .size(Files.size(sqlFile))
      .build();

    String longError = "e".repeat(1200);
    doThrow(new RuntimeException(longError)).when(openAiProvider)
      .chatWithRetry(anyString(), anyString(), anyInt(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), eq(32000), any());

    FileProcessingResult result = manager.processFile(file);

    assertFalse(result.isSuccess());
    assertEquals(12L, result.getFileId());
    assertNotNull(result.getErrorMessage());
    assertEquals(1000, result.getErrorMessage().length());
    verify(sqlFileDataService, never()).saveMetaData(any());
  }

  @Test
  @DisplayName("processSqlFiles updates job progress and batch status updates")
  void processSqlFiles_updatesProgressAndBatchStatuses() {
    FileMetaData successFile = FileMetaData.builder().id(1L).filePath("/tmp/a.sql").build();
    FileMetaData failedFile = FileMetaData.builder().id(2L).filePath("/tmp/b.sql").build();

    when(sqlFileDataService.fetchFilesToProcess()).thenReturn(List.of(successFile, failedFile));
    when(batchJobRepository.findByJobId("job-1")).thenReturn(Optional.of(new BatchJobEntity()));
    when(fileMetaDataBatchRepository.batchUpdateStatus(anyList(), eq("QUEUED"))).thenReturn(1);
    when(fileMetaDataBatchRepository.batchUpdateStatusAndError(anyMap())).thenReturn(1);

    SqlFileProcessingManager spyManager = spy(manager);
    doAnswer(invocation -> {
      FileMetaData file = invocation.getArgument(0);
      if (file.getId().equals(1L)) {
        return FileProcessingResult.success(1L, 2);
      }
      return FileProcessingResult.failure(2L, "failed");
    }).when(spyManager).processFile(any(FileMetaData.class));

    spyManager.processSqlFiles("job-1");

    verify(sqlFileDataService).fetchFilesToProcess();
    verify(fileMetaDataBatchRepository).batchUpdateStatus(argThat(ids -> ids.size() == 1 && ids.contains(1L)), eq("QUEUED"));
    verify(fileMetaDataBatchRepository).batchUpdateStatusAndError(argThat(map -> "failed".equals(map.get(2L))));
    verify(batchJobRepository, atLeastOnce()).save(any(BatchJobEntity.class));
  }

  @Test
  @DisplayName("retryFailedFiles exits when no files are eligible")
  void retryFailedFiles_whenNoEligibleFiles_exitsEarly() {
    when(sqlFileDataService.fetchFilesForRetry(3)).thenReturn(List.of());

    manager.retryFailedFiles();

    verify(sqlFileDataService).fetchFilesForRetry(3);
    verify(sqlFileDataService, never()).updateFilesForRetry(any());
    verifyNoInteractions(fileMetaDataBatchRepository);
  }

  @Test
  @DisplayName("retryFailedFiles increments retry count and applies batch updates")
  void retryFailedFiles_whenEligibleFiles_processesAndUpdates() {
    FileMetaData successFile = FileMetaData.builder().id(11L).filePath("/tmp/retry1.sql").retryCount(null).errorMessage("old").status("ERROR").build();
    FileMetaData failedFile = FileMetaData.builder().id(12L).filePath("/tmp/retry2.sql").retryCount(1).errorMessage("old").status("ERROR").build();

    List<FileMetaData> retryFiles = new ArrayList<>(List.of(successFile, failedFile));
    when(sqlFileDataService.fetchFilesForRetry(3)).thenReturn(retryFiles);
    when(fileMetaDataBatchRepository.batchUpdateStatus(anyList(), eq("QUEUED"))).thenReturn(1);
    when(fileMetaDataBatchRepository.batchUpdateStatusAndError(anyMap())).thenReturn(1);

    SqlFileProcessingManager spyManager = spy(manager);
    doAnswer(invocation -> {
      FileMetaData file = invocation.getArgument(0);
      if (file.getId().equals(11L)) {
        return FileProcessingResult.success(11L, 1);
      }
      return FileProcessingResult.failure(12L, "retry failed");
    }).when(spyManager).processFile(any(FileMetaData.class));

    spyManager.retryFailedFiles();

    ArgumentCaptor<List<FileMetaData>> retryCaptor = ArgumentCaptor.forClass(List.class);
    verify(sqlFileDataService).updateFilesForRetry(retryCaptor.capture());
    List<FileMetaData> updatedForRetry = retryCaptor.getValue();

    assertEquals(2, updatedForRetry.size());
    assertEquals(1, updatedForRetry.get(0).getRetryCount());
    assertEquals(2, updatedForRetry.get(1).getRetryCount());
    assertEquals("INIT", updatedForRetry.get(0).getStatus());
    assertEquals("INIT", updatedForRetry.get(1).getStatus());
    assertNull(updatedForRetry.get(0).getErrorMessage());
    assertNull(updatedForRetry.get(1).getErrorMessage());

    verify(fileMetaDataBatchRepository).batchUpdateStatus(argThat(ids -> ids.size() == 1 && ids.contains(11L)), eq("QUEUED"));
    verify(fileMetaDataBatchRepository).batchUpdateStatusAndError(argThat(map -> "retry failed".equals(map.get(12L))));
  }
}
