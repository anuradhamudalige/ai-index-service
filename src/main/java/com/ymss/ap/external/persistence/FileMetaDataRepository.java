package com.ymss.ap.external.persistence;

import com.ymss.ap.application.files.model.FileMetaData;

import java.util.List;
import java.util.Optional;

public interface FileMetaDataRepository {
  Optional<FileMetaData> findById(Long id);

  void saveAll(List<FileMetaData> fileMetaDataList);

  List<FileMetaData> findAll(); // Added for snapshot deduplication

  List<FileMetaData> findByStatusNotIn(List<String> statuses);

  void updateStatus(Long id, String status);

  /**
   * Find files by status and retry count less than the specified value.
   * Used for finding files eligible for retry.
   */
  List<FileMetaData> findByStatusAndRetryCountLessThan(String status, Integer maxRetries);

  /**
   * Update file metadata with status, error message, and retry count atomically.
   *
   * @param id           the file metadata ID
   * @param status       the new status
   * @param errorMessage the error message (can be null)
   * @param retryCount   the new retry count
   */
  void updateStatusAndError(Long id, String status, String errorMessage, Integer retryCount);
}
