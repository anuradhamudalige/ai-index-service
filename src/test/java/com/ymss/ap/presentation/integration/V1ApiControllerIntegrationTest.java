package com.ymss.ap.presentation.integration;
import com.ymss.ap.application.files.model.BatchJobStatus;
import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.application.files.service.BatchJobService;
import com.ymss.ap.application.files.service.FileMetaDataService;
import com.ymss.ap.application.files.service.SqlFileProcessingManager;
import com.ymss.ap.application.indexing.AiIndexingService;
import com.ymss.ap.application.indexing.IndexUploadService;
import com.ymss.ap.external.persistence.sqlserver.batchJob.entity.BatchJobEntity;
import com.ymss.ap.presentation.delegate.V1ApiDelegateController;
import com.ymss.ap.presentation.model.IndexOperationResult;
import com.ymss.ap.swagger.api.V1Api;
import com.ymss.ap.swagger.api.V1ApiController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = V1ApiController.class)
@Import(V1ApiDelegateController.class)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("V1ApiController - Integration Tests")
class V1ApiControllerIntegrationTest {

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private FileMetaDataService fileMetaDataService;

  @MockitoBean
  private AiIndexingService aiIndexingService;

  @MockitoBean
  private SqlFileProcessingManager sqlFileProcessingManager;

  @MockitoBean
  private BatchJobService batchJobService;

  @MockitoBean
  private IndexUploadService indexUploadService;


  @Test
  @DisplayName("GET /v1/files/{id} returns metadata payload")
  void getFileMetadataById_returnsMetadataPayload() throws Exception {
    FileMetaData metadata = FileMetaData.builder()
      .id(11L)
      .fileName("order.sql")
      .extension("sql")
      .filePath("/tmp/order.sql")
      .status("SUCCESS")
      .size(100L)
      .checksum("chk-11")
      .lastModified(Instant.parse("2026-03-18T08:10:00Z"))
      .build();
    when(fileMetaDataService.findById(11L)).thenReturn(Optional.of(metadata));

    mockMvc.perform(get(V1Api.PATH_GET_FILE_METADATA_BY_ID.replace("{id}", "11")))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.id").value(11))
      .andExpect(jsonPath("$.fileName").value("order.sql"))
      .andExpect(jsonPath("$.status").value("SUCCESS"))
      .andExpect(jsonPath("$.lastModified").value("2026-03-18T08:10:00Z"));
  }

  @Test
  @DisplayName("GET /v1/files/{id} returns 404 when metadata is missing")
  void getFileMetadataById_whenMissing_returns404() throws Exception {
    when(fileMetaDataService.findById(99L)).thenReturn(Optional.empty());

    mockMvc.perform(get(V1Api.PATH_GET_FILE_METADATA_BY_ID.replace("{id}", "99")))
      .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("POST /v1/index/create returns 201 when index creation succeeds")
  void buildAzureAiIndex_whenSuccess_returns201() throws Exception {
    when(aiIndexingService.createIndex(any())).thenReturn(new IndexOperationResult("SUCCESS", "created"));

    mockMvc.perform(post(V1Api.PATH_BUILD_AZURE_AI_INDEX)
        .contentType(MediaType.APPLICATION_JSON)
        .content("{\"indexName\":\"sql-index\"}"))
      .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("DELETE /v1/index/{name} returns 404 when index does not exist")
  void deleteAzureAiIndex_whenMissing_returns404() throws Exception {
    when(aiIndexingService.deleteIndex("missing-index")).thenReturn(new IndexOperationResult("NOT_FOUND", "missing"));

    mockMvc.perform(delete(V1Api.PATH_DELETE_AZURE_AI_INDEX.replace("{name}", "missing-index")))
      .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("POST /v1/sql/parse returns accepted with queued job")
  void triggerSqlParsing_returnsAcceptedJobPayload() throws Exception {
    when(batchJobService.submitJob()).thenReturn("job-202");

    mockMvc.perform(post(V1Api.PATH_TRIGGER_SQL_PARSING))
      .andExpect(status().isAccepted())
      .andExpect(jsonPath("$.jobId").value("job-202"))
      .andExpect(jsonPath("$.status").value("QUEUED"));
  }

  @Test
  @DisplayName("GET /v1/sql/parse/{jobId}/status returns mapped status payload")
  void getBatchJobStatus_returnsStatusPayload() throws Exception {
    BatchJobEntity entity = BatchJobEntity.builder()
      .jobId("job-55")
      .status(BatchJobStatus.PROCESSING)
      .totalFiles(10)
      .processedFiles(7)
      .successfulFiles(6)
      .failedFiles(1)
      .errorMessage("one failed")
      .createdAt(LocalDateTime.of(2026, 3, 20, 1, 2, 3))
      .startedAt(LocalDateTime.of(2026, 3, 20, 1, 5, 0))
      .completedAt(LocalDateTime.of(2026, 3, 20, 1, 10, 0))
      .build();
    when(batchJobService.getJobStatus("job-55")).thenReturn(entity);

    mockMvc.perform(get(V1Api.PATH_GET_BATCH_JOB_STATUS.replace("{jobId}", "job-55")))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.jobId").value("job-55"))
      .andExpect(jsonPath("$.status").value("PROCESSING"))
      .andExpect(jsonPath("$.totalFiles").value(10))
      .andExpect(jsonPath("$.processedFiles").value(7))
      .andExpect(jsonPath("$.progress").value(70.0))
      .andExpect(jsonPath("$.durationSeconds").value(300))
      .andExpect(jsonPath("$.errorMessage").value("one failed"));
  }

  @Test
  @DisplayName("POST /v1/sql/retry returns accepted and triggers retry flow")
  void retrySqlParsing_returnsAccepted() throws Exception {
    mockMvc.perform(post(V1Api.PATH_RETRY_SQL_PARSING))
      .andExpect(status().isAccepted());

    verify(sqlFileProcessingManager).retryFailedFiles();
  }

  @Test
  @DisplayName("POST /v1/sql/retry returns 500 when retry trigger fails")
  void retrySqlParsing_whenFailure_returns500() throws Exception {
    doThrow(new RuntimeException("retry failed")).when(sqlFileProcessingManager).retryFailedFiles();

    mockMvc.perform(post(V1Api.PATH_RETRY_SQL_PARSING))
      .andExpect(status().isInternalServerError());
  }

  @Test
  @DisplayName("POST /v1/index/{indexName}/upload returns accepted job payload")
  void uploadToAzureAiIndex_whenSuccess_returnsAccepted() throws Exception {
    when(indexUploadService.startIndexUpload("sql-index")).thenReturn("upload-1");

    mockMvc.perform(post(V1Api.PATH_UPLOAD_TO_AZURE_AI_INDEX.replace("{indexName}", "sql-index")))
      .andExpect(status().isAccepted())
      .andExpect(jsonPath("$.jobId").value("upload-1"))
      .andExpect(jsonPath("$.status").value("QUEUED"));
  }

  @Test
  @DisplayName("POST /v1/index/{indexName}/upload returns 404 when index is missing")
  void uploadToAzureAiIndex_whenIndexMissing_returns404() throws Exception {
    when(indexUploadService.startIndexUpload("sql-index")).thenThrow(new RuntimeException("index does not exist"));

    mockMvc.perform(post(V1Api.PATH_UPLOAD_TO_AZURE_AI_INDEX.replace("{indexName}", "sql-index")))
      .andExpect(status().isNotFound());
  }
}

