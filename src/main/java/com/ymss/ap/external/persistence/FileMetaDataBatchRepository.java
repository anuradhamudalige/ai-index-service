package com.ymss.ap.external.persistence;

import java.util.List;
import java.util.Map;

/**
 * Repository for batch database operations on file metadata.
 * Uses JDBC batch updates for better performance compared to individual JPA saves.
 */
public interface FileMetaDataBatchRepository {

  /**
   * Batch update status for multiple files.
   *
   * @param ids    list of file metadata IDs to update
   * @param status new status value
   * @return number of records updated
   */
  int batchUpdateStatus(List<Long> ids, String status);

  /**
   * Batch update status and error message for multiple files.
   *
   * @param failures map of file metadata ID to error message
   * @return number of records updated
   */
  int batchUpdateStatusAndError(Map<Long, String> failures);
}
