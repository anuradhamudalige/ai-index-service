package com.ymss.ap.application.files.service;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.application.files.model.ProcessingStatus;
import com.ymss.ap.application.files.model.SqlMetaData;
import com.ymss.ap.external.persistence.FileMetaDataRepository;
import com.ymss.ap.external.persistence.SqlMetaDataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service for transactional database operations.
 * Separated from SqlFileProcessingManager to avoid circular dependencies.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SqlFileDataService {
  private final FileMetaDataRepository fileMetaDataRepository;
  private final SqlMetaDataRepository sqlMetaDataRepository;

  /**
   * Fetch files to process in a short-lived read-only transaction.
   * This ensures the connection is released immediately after the query completes.
   *
   * @return list of files to process
   */
  @Transactional(readOnly = true, timeout = 10)
  public List<FileMetaData> fetchFilesToProcess() {
    return fileMetaDataRepository.findByStatusNotIn(ProcessingStatus.getNotCompletedStatusStrings());
  }

  /**
   * Fetch files for retry in a short-lived read-only transaction.
   * This ensures the connection is released immediately after the query completes.
   *
   * @param maxRetries maximum retry count
   * @return list of files eligible for retry
   */
  @Transactional(readOnly = true, timeout = 10)
  public List<FileMetaData> fetchFilesForRetry(int maxRetries) {
    return fileMetaDataRepository.findByStatusAndRetryCountLessThan("ERROR", maxRetries);
  }

  /**
   * Update files for retry in a short-lived transaction.
   * This ensures the connection is released immediately after the update completes.
   *
   * @param errorFiles list of files to update
   */
  @Transactional(timeout = 30)
  public void updateFilesForRetry(List<FileMetaData> errorFiles) {
    fileMetaDataRepository.saveAll(errorFiles);
  }

  /**
   * Save SQL metadata to database in a new short-lived transaction.
   * This keeps the transaction duration minimal (only during DB write).
   *
   * @param metaDataList list of SQL metadata to save
   */
  @Transactional(propagation = Propagation.REQUIRES_NEW, timeout = 30)
  public void saveMetaData(List<SqlMetaData> metaDataList) {
    sqlMetaDataRepository.saveAll(metaDataList);
  }
}
