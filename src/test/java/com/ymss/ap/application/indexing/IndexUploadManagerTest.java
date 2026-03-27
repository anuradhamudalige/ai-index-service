package com.ymss.ap.application.indexing;

import com.ymss.ap.application.files.model.*;
import com.ymss.ap.application.files.service.BatchJobService;
import com.ymss.ap.application.indexing.configuration.GitHubPathProperties;
import com.ymss.ap.application.indexing.configuration.IndexUploadProperties;
import com.ymss.ap.application.indexing.model.AiSearchSqlIndexDocument;
import com.ymss.ap.external.api.azure.openai.OpenAiProvider;
import com.ymss.ap.external.persistence.FileMetaDataRepository;
import com.ymss.ap.external.persistence.SqlMetaDataRepository;
import com.ymss.ap.external.persistence.sqlserver.batchJob.entity.BatchJobEntity;
import com.ymss.ap.external.persistence.sqlserver.batchJob.repository.BatchJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.anyList;
import static org.mockito.Mockito.argThat;

@ExtendWith(MockitoExtension.class)
@DisplayName("IndexUploadManager - Unit Tests")
class IndexUploadManagerTest {

  @Mock
  private OpenAiProvider openAiProvider;

  @Mock
  private SqlMetaDataRepository sqlMetaDataRepository;

  @Mock
  private FileMetaDataRepository fileMetaDataRepository;

  @Mock
  private BatchJobService batchJobService;

  @Mock
  private BatchJobRepository batchJobRepository;

  @Mock
  private IndexUploadExecutor indexUploadExecutor;

  private IndexUploadManager indexUploadManager;

  @BeforeEach
  void setUp() {
    IndexUploadProperties properties = new IndexUploadProperties();
    properties.setBatchSize(10);
    properties.setUploadBatchSize(1);
    properties.setMaxConcurrentEmbeddingThreads(1);
    properties.setEmbeddingTimeoutSeconds(2);

    GitHubPathProperties gitHubPathProperties = new GitHubPathProperties();
    gitHubPathProperties.setRootPath("/workspace/root");

    indexUploadManager = new IndexUploadManager(
      openAiProvider,
      sqlMetaDataRepository,
      fileMetaDataRepository,
      batchJobService,
      batchJobRepository,
      indexUploadExecutor,
      properties,
      gitHubPathProperties
    );
  }

  @Test
  @DisplayName("startIndexUpload throws when target index does not exist")
  void startIndexUpload_whenIndexMissing_throwsIllegalArgumentException() {
    when(openAiProvider.validateIndexExists("missing-index")).thenReturn(false);

    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
      () -> indexUploadManager.startIndexUpload("missing-index"));

    assertEquals("Index 'missing-index' does not exist", exception.getMessage());
    verify(batchJobRepository, never()).save(any());
    verify(indexUploadExecutor, never()).executeAsync(anyString(), anyString());
  }

  @Test
  @DisplayName("startIndexUpload creates queued job and triggers async execution")
  void startIndexUpload_whenValidIndex_createsJobAndTriggersAsyncExecution() {
    when(openAiProvider.validateIndexExists("sales-index")).thenReturn(true);

    String jobId = indexUploadManager.startIndexUpload("sales-index");

    assertNotNull(jobId);

    ArgumentCaptor<BatchJobEntity> jobCaptor = ArgumentCaptor.forClass(BatchJobEntity.class);
    verify(batchJobRepository).save(jobCaptor.capture());
    BatchJobEntity savedJob = jobCaptor.getValue();

    assertEquals(jobId, savedJob.getJobId());
    assertEquals(BatchJobStatus.QUEUED, savedJob.getStatus());
    assertNotNull(savedJob.getCreatedAt());

    verify(indexUploadExecutor).executeAsync(jobId, "sales-index");
  }

  @Test
  @DisplayName("executeIndexUpload uploads records and marks them indexed")
  void executeIndexUpload_whenSuccessful_uploadsAndMarksIndexed() {
    BatchJobEntity job = BatchJobEntity.builder().jobId("job-1").status(BatchJobStatus.QUEUED).build();
    when(batchJobRepository.findByJobId("job-1")).thenReturn(Optional.of(job));

    SqlMetaData first = sqlMetaData(1L, 100L, "CUSTOMER", "id, name", "orders.id, orders.customer_id");
    SqlMetaData second = sqlMetaData(2L, 101L, "ORDER", "id, total", "orders.customer_id");

    when(sqlMetaDataRepository.findByStatus(eq(ProcessingStatus.QUEUED), any()))
      .thenReturn(new PageImpl<>(List.of(first, second), PageRequest.of(0, 10), 2));

    when(fileMetaDataRepository.findById(100L)).thenReturn(Optional.of(fileMetaData(100L, "/workspace/root/repo/sql/one.sql")));
    when(fileMetaDataRepository.findById(101L)).thenReturn(Optional.of(fileMetaData(101L, "/workspace/root/repo/sql/two.sql")));
    when(openAiProvider.getEmbedding(anyString())).thenReturn(List.of(0.11f, 0.22f));
    List<AiSearchSqlIndexDocument> uploadedDocuments = new ArrayList<>();
    doAnswer(invocation -> {
      uploadedDocuments.addAll(invocation.getArgument(1));
      return null;
    }).when(openAiProvider).uploadDocuments(eq("sales-index"), anyList());

    indexUploadManager.executeIndexUpload("job-1", "sales-index");

    verify(batchJobService).updateJobProgress("job-1", 2, 2, 2, 0);
    verify(sqlMetaDataRepository).updateStatus(1L, ProcessingStatus.INDEXED, null);
    verify(sqlMetaDataRepository).updateStatus(2L, ProcessingStatus.INDEXED, null);

    verify(openAiProvider, times(2)).uploadDocuments(eq("sales-index"), anyList());

    assertEquals(2, uploadedDocuments.size());
    AiSearchSqlIndexDocument firstDoc = uploadedDocuments.stream()
      .filter(d -> "1".equals(d.getId()))
      .findFirst()
      .orElseThrow();

    assertEquals("CUSTOMER", firstDoc.getEntityName());
    assertEquals(List.of("id", "name"), firstDoc.getColumns());
    assertEquals(List.of("orders.id", "orders.customer_id"), firstDoc.getReferencedColumns());
    assertEquals("TABLE:ORDERS", firstDoc.getReferencedObjectsText());
    assertTrue(firstDoc.getFilePath().contains("/repo/blob//sql/one.sql"));
    assertNotNull(firstDoc.getLastModified());

    assertEquals(BatchJobStatus.COMPLETED, job.getStatus());
    assertNotNull(job.getCompletedAt());
    verify(batchJobRepository, atLeast(2)).save(job);
  }

  @Test
  @DisplayName("executeIndexUpload marks records as ERROR when upload fails")
  void executeIndexUpload_whenUploadFails_marksRecordsError() {
    BatchJobEntity job = BatchJobEntity.builder().jobId("job-2").status(BatchJobStatus.QUEUED).build();
    when(batchJobRepository.findByJobId("job-2")).thenReturn(Optional.of(job));

    SqlMetaData row = sqlMetaData(10L, 200L, "PRODUCT", "id, name", "products.id");
    when(sqlMetaDataRepository.findByStatus(eq(ProcessingStatus.QUEUED), any()))
      .thenReturn(new PageImpl<>(List.of(row), PageRequest.of(0, 10), 1));

    when(fileMetaDataRepository.findById(200L)).thenReturn(Optional.of(fileMetaData(200L, "/workspace/root/repo/sql/p.sql")));
    when(openAiProvider.getEmbedding(anyString())).thenReturn(List.of(0.1f, 0.2f));
    doThrow(new RuntimeException("upload unavailable"))
      .when(openAiProvider).uploadDocuments(eq("sales-index"), anyList());

    indexUploadManager.executeIndexUpload("job-2", "sales-index");

    verify(batchJobService).updateJobProgress("job-2", 1, 1, 0, 1);
    verify(sqlMetaDataRepository).updateStatus(eq(10L), eq(ProcessingStatus.ERROR),
      argThat(message -> message != null && message.contains("Upload failed: upload unavailable")));

    assertEquals(BatchJobStatus.COMPLETED, job.getStatus());
    assertNotNull(job.getCompletedAt());
  }

  @Test
  @DisplayName("executeIndexUpload marks job as FAILED and truncates long errors")
  void executeIndexUpload_whenUnexpectedFailure_marksJobFailedAndTruncatesError() {
    BatchJobEntity job = BatchJobEntity.builder().jobId("job-3").status(BatchJobStatus.QUEUED).build();
    when(batchJobRepository.findByJobId("job-3")).thenReturn(Optional.of(job));

    String longError = "x".repeat(2200);
    when(sqlMetaDataRepository.findByStatus(eq(ProcessingStatus.QUEUED), any()))
      .thenThrow(new RuntimeException(longError));

    RuntimeException exception = assertThrows(RuntimeException.class,
      () -> indexUploadManager.executeIndexUpload("job-3", "sales-index"));

    assertTrue(exception.getMessage().startsWith("Index upload failed:"));
    assertEquals(BatchJobStatus.FAILED, job.getStatus());
    assertNotNull(job.getCompletedAt());
    assertNotNull(job.getErrorMessage());
    assertEquals(2000, job.getErrorMessage().length());
    verify(batchJobRepository, atLeast(2)).save(job);
  }

  private SqlMetaData sqlMetaData(Long id, Long fileId, String entityName, String columns, String referencedColumns) {
    return SqlMetaData.builder()
      .id(id)
      .fileMetadataId(fileId)
      .entityType("TABLE")
      .entityName(entityName)
      .columns(columns)
      .referencedColumns(referencedColumns)
      .referencedObjects(List.of(ReferencedObject.builder().type("TABLE").name("ORDERS").build()))
      .sqlText("select * from dual")
      .businessDescription("Business context")
      .build();
  }

  private FileMetaData fileMetaData(Long id, String path) {
    return FileMetaData.builder()
      .id(id)
      .filePath(path)
      .lastModified(Instant.parse("2025-01-02T10:15:30Z"))
      .build();
  }
}

