package com.ymss.ap.presentation.delegate;

import com.ymss.ap.application.files.model.BatchJobStatus;
import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.application.files.service.BatchJobService;
import com.ymss.ap.application.files.service.FileMetaDataService;
import com.ymss.ap.application.files.service.SqlFileProcessingManager;
import com.ymss.ap.application.indexing.AiIndexingService;
import com.ymss.ap.application.indexing.IndexUploadService;
import com.ymss.ap.external.persistence.sqlserver.batchJob.entity.BatchJobEntity;
import com.ymss.ap.presentation.model.IndexOperationResult;
import com.ymss.ap.swagger.model.BatchJobResponse;
import com.ymss.ap.swagger.model.BatchJobStatusResponse;
import com.ymss.ap.swagger.model.CreateIndexRequest;
import com.ymss.ap.swagger.model.FileMetadataDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("V1ApiDelegateController - Unit Tests")
class V1ApiDelegateControllerTest {

  @Mock
  private FileMetaDataService fileMetaDataService;

  @Mock
  private AiIndexingService aiIndexingService;

  @Mock
  private SqlFileProcessingManager sqlFileProcessingManager;

  @Mock
  private BatchJobService batchJobService;

  @Mock
  private IndexUploadService indexUploadService;

  @InjectMocks
  private V1ApiDelegateController controller;

  @Test
  @DisplayName("getFileMetadataById returns 200 with mapped payload when record exists")
  void getFileMetadataById_whenRecordExists_returnsOk() {
    FileMetaData metadata = FileMetaData.builder()
      .id(7L)
      .fileName("schema.sql")
      .extension("sql")
      .filePath("/tmp/schema.sql")
      .status("READY")
      .size(123L)
      .checksum("abc123")
      .lastModified(Instant.parse("2026-03-20T10:15:30Z"))
      .build();

    when(fileMetaDataService.findById(7L)).thenReturn(Optional.of(metadata));

    ResponseEntity<FileMetadataDto> response = controller.getFileMetadataById(7);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(7, response.getBody().getId());
    assertEquals("schema.sql", response.getBody().getFileName());
    assertEquals("sql", response.getBody().getExtension());
    assertEquals(123, response.getBody().getSize());
    assertEquals(OffsetDateTime.parse("2026-03-20T10:15:30Z"), response.getBody().getLastModified());
  }

  @Test
  @DisplayName("getFileMetadataById returns 404 when record does not exist")
  void getFileMetadataById_whenRecordMissing_returnsNotFound() {
    when(fileMetaDataService.findById(9L)).thenReturn(Optional.empty());

    ResponseEntity<FileMetadataDto> response = controller.getFileMetadataById(9);

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    assertNull(response.getBody());
  }

  @Test
  @DisplayName("buildAzureAiIndex maps SUCCESS status to 201")
  void buildAzureAiIndex_whenSuccess_returnsCreated() {
    when(aiIndexingService.createIndex(any())).thenReturn(new IndexOperationResult("SUCCESS", "ok"));

    ResponseEntity<Void> response = controller.buildAzureAiIndex(new CreateIndexRequest().indexName("idx"));

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
  }

  @Test
  @DisplayName("buildAzureAiIndex maps ERROR status to 500")
  void buildAzureAiIndex_whenError_returnsInternalServerError() {
    when(aiIndexingService.createIndex(any())).thenReturn(new IndexOperationResult("ERROR", "failed"));

    ResponseEntity<Void> response = controller.buildAzureAiIndex(new CreateIndexRequest().indexName("idx"));

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
  }

  @Test
  @DisplayName("buildAzureAiIndex maps unknown status to 400")
  void buildAzureAiIndex_whenUnknownStatus_returnsBadRequest() {
    when(aiIndexingService.createIndex(any())).thenReturn(new IndexOperationResult("INVALID", "bad input"));

    ResponseEntity<Void> response = controller.buildAzureAiIndex(new CreateIndexRequest().indexName("idx"));

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
  }

  @Test
  @DisplayName("deleteAzureAiIndex returns 200 when delete succeeds")
  void deleteAzureAiIndex_whenSuccess_returnsOk() {
    when(aiIndexingService.deleteIndex("idx")).thenReturn(new IndexOperationResult("SUCCESS", "deleted"));

    ResponseEntity<Void> response = controller.deleteAzureAiIndex("idx");

    assertEquals(HttpStatus.OK, response.getStatusCode());
  }

  @Test
  @DisplayName("deleteAzureAiIndex returns 404 when index is missing")
  void deleteAzureAiIndex_whenNotFound_returnsNotFound() {
    when(aiIndexingService.deleteIndex("idx")).thenReturn(new IndexOperationResult("NOT_FOUND", "missing"));

    ResponseEntity<Void> response = controller.deleteAzureAiIndex("idx");

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
  }

  @Test
  @DisplayName("deleteAzureAiIndex returns 500 for other statuses")
  void deleteAzureAiIndex_whenUnknownStatus_returnsInternalServerError() {
    when(aiIndexingService.deleteIndex("idx")).thenReturn(new IndexOperationResult("ERROR", "failed"));

    ResponseEntity<Void> response = controller.deleteAzureAiIndex("idx");

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
  }

  @Test
  @DisplayName("triggerSqlParsing returns accepted response with queued status")
  void triggerSqlParsing_whenServiceSucceeds_returnsAcceptedResponse() {
    when(batchJobService.submitJob()).thenReturn("job-100");

    ResponseEntity<BatchJobResponse> response = controller.triggerSqlParsing();

    assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("job-100", response.getBody().getJobId());
    assertEquals(BatchJobResponse.StatusEnum.QUEUED, response.getBody().getStatus());
  }

  @Test
  @DisplayName("triggerSqlParsing returns 500 when submit fails")
  void triggerSqlParsing_whenServiceThrows_returnsInternalServerError() {
    when(batchJobService.submitJob()).thenThrow(new RuntimeException("boom"));

    ResponseEntity<BatchJobResponse> response = controller.triggerSqlParsing();

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
    assertNull(response.getBody());
  }

  @Test
  @DisplayName("getBatchJobStatus returns 200 with mapped payload when job exists")
  void getBatchJobStatus_whenJobExists_returnsMappedResponse() {
    LocalDateTime createdAt = LocalDateTime.of(2026, 3, 25, 8, 0, 0);
    LocalDateTime startedAt = LocalDateTime.of(2026, 3, 25, 8, 5, 0);
    LocalDateTime completedAt = LocalDateTime.of(2026, 3, 25, 8, 7, 0);

    BatchJobEntity entity = BatchJobEntity.builder()
      .jobId("job-1")
      .status(BatchJobStatus.PROCESSING)
      .totalFiles(8)
      .processedFiles(4)
      .successfulFiles(3)
      .failedFiles(1)
      .errorMessage("partial failure")
      .createdAt(createdAt)
      .startedAt(startedAt)
      .completedAt(completedAt)
      .build();

    when(batchJobService.getJobStatus("job-1")).thenReturn(entity);

    ResponseEntity<BatchJobStatusResponse> response = controller.getBatchJobStatus("job-1");

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("job-1", response.getBody().getJobId());
    assertEquals(BatchJobStatusResponse.StatusEnum.PROCESSING, response.getBody().getStatus());
    assertEquals(8, response.getBody().getTotalFiles());
    assertEquals(4, response.getBody().getProcessedFiles());
    assertEquals(50.0, response.getBody().getProgress());
    assertEquals(120L, response.getBody().getDurationSeconds());
    assertEquals("partial failure", response.getBody().getErrorMessage());
    assertEquals(OffsetDateTime.of(createdAt, ZoneOffset.UTC), response.getBody().getCreatedAt());
    assertEquals(OffsetDateTime.of(startedAt, ZoneOffset.UTC), response.getBody().getStartedAt());
    assertEquals(OffsetDateTime.of(completedAt, ZoneOffset.UTC), response.getBody().getCompletedAt());
  }

  @Test
  @DisplayName("getBatchJobStatus returns 404 when job is missing")
  void getBatchJobStatus_whenMissing_returnsNotFound() {
    when(batchJobService.getJobStatus("missing")).thenReturn(null);

    ResponseEntity<BatchJobStatusResponse> response = controller.getBatchJobStatus("missing");

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
    assertNull(response.getBody());
  }

  @Test
  @DisplayName("getBatchJobStatus returns 500 when service throws")
  void getBatchJobStatus_whenServiceThrows_returnsInternalServerError() {
    when(batchJobService.getJobStatus("job-1")).thenThrow(new RuntimeException("boom"));

    ResponseEntity<BatchJobStatusResponse> response = controller.getBatchJobStatus("job-1");

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
    assertNull(response.getBody());
  }

  @Test
  @DisplayName("retrySqlParsing returns 202 when retry trigger succeeds")
  void retrySqlParsing_whenSuccess_returnsAccepted() {
    ResponseEntity<Void> response = controller.retrySqlParsing();

    assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
    verify(sqlFileProcessingManager).retryFailedFiles();
  }

  @Test
  @DisplayName("retrySqlParsing returns 500 when retry trigger fails")
  void retrySqlParsing_whenFailure_returnsInternalServerError() {
    doThrow(new RuntimeException("boom")).when(sqlFileProcessingManager).retryFailedFiles();

    ResponseEntity<Void> response = controller.retrySqlParsing();

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
  }

  @Test
  @DisplayName("uploadToAzureAiIndex returns 400 when index name is null")
  void uploadToAzureAiIndex_whenIndexNameNull_returnsBadRequest() {
    ResponseEntity<BatchJobResponse> response = controller.uploadToAzureAiIndex(null);

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    verify(indexUploadService, never()).startIndexUpload(any());
  }

  @Test
  @DisplayName("uploadToAzureAiIndex returns 400 when index name is blank")
  void uploadToAzureAiIndex_whenIndexNameBlank_returnsBadRequest() {
    ResponseEntity<BatchJobResponse> response = controller.uploadToAzureAiIndex("  ");

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    verify(indexUploadService, never()).startIndexUpload(any());
  }

  @Test
  @DisplayName("uploadToAzureAiIndex returns 202 and queued body when upload starts")
  void uploadToAzureAiIndex_whenSuccess_returnsAccepted() {
    when(indexUploadService.startIndexUpload("idx")).thenReturn("job-upload-1");

    ResponseEntity<BatchJobResponse> response = controller.uploadToAzureAiIndex("idx");

    assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("job-upload-1", response.getBody().getJobId());
    assertEquals(BatchJobResponse.StatusEnum.QUEUED, response.getBody().getStatus());
  }

  @Test
  @DisplayName("uploadToAzureAiIndex returns 400 when request is invalid")
  void uploadToAzureAiIndex_whenIllegalArgument_returnsBadRequest() {
    when(indexUploadService.startIndexUpload("idx")).thenThrow(new IllegalArgumentException("invalid"));

    ResponseEntity<BatchJobResponse> response = controller.uploadToAzureAiIndex("idx");

    assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
  }

  @Test
  @DisplayName("uploadToAzureAiIndex returns 404 when index does not exist")
  void uploadToAzureAiIndex_whenIndexMissing_returnsNotFound() {
    when(indexUploadService.startIndexUpload("idx")).thenThrow(new RuntimeException("Index 'idx' does not exist"));

    ResponseEntity<BatchJobResponse> response = controller.uploadToAzureAiIndex("idx");

    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
  }

  @Test
  @DisplayName("uploadToAzureAiIndex returns 500 for unexpected runtime errors")
  void uploadToAzureAiIndex_whenUnexpectedRuntimeError_returnsInternalServerError() {
    when(indexUploadService.startIndexUpload("idx")).thenThrow(new RuntimeException("timeout"));

    ResponseEntity<BatchJobResponse> response = controller.uploadToAzureAiIndex("idx");

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
  }
}

