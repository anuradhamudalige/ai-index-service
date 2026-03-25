package com.ymss.ap.external.persistence.sqlserver.fileMetaData;

import com.ymss.ap.external.persistence.FileMetaDataBatchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * SQL Server implementation of FileMetaDataBatchRepository using JDBC batch operations.
 * Provides efficient batch updates to avoid N individual database calls.
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class FileMetaDataBatchRepositoryImpl implements FileMetaDataBatchRepository {

  private final JdbcTemplate jdbcTemplate;

  /**
   * Batch update status for multiple files using JDBC batch update.
   * Creates a new transaction for each batch to avoid holding connections during API calls.
   *
   * @param ids    list of file metadata IDs to update
   * @param status new status value
   * @return number of records updated
   */
  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW, timeout = 30)
  public int batchUpdateStatus(List<Long> ids, String status) {
    if (ids == null || ids.isEmpty()) {
      log.debug("No file IDs provided for batch status update");
      return 0;
    }

    String sql = "UPDATE file_metadata SET status = ? WHERE id = ?";

    int[][] updateCounts = jdbcTemplate.batchUpdate(
      sql,
      ids,
      ids.size(),
      (ps, id) -> {
        ps.setString(1, status);
        ps.setLong(2, id);
      }
    );

    int totalUpdated = 0;
    for (int[] batchResult : updateCounts) {
      for (int count : batchResult) {
        totalUpdated += count;
      }
    }

    log.info("Batch updated status to '{}' for {} files (affected {} records)",
      status, ids.size(), totalUpdated);

    return totalUpdated;
  }

  /**
   * Batch update status and error message for failed files.
   * Increments retry count for each failed file.
   *
   * @param failures map of file metadata ID to error message
   * @return number of records updated
   */
  @Override
  @Transactional(propagation = Propagation.REQUIRES_NEW, timeout = 30)
  public int batchUpdateStatusAndError(Map<Long, String> failures) {
    if (failures == null || failures.isEmpty()) {
      log.debug("No failures provided for batch error update");
      return 0;
    }

    String sql = "UPDATE file_metadata SET status = 'ERROR', error_message = ?, retry_count = retry_count + 1 WHERE id = ?";

    List<Map.Entry<Long, String>> entries = failures.entrySet().stream().toList();

    int[][] updateCounts = jdbcTemplate.batchUpdate(
      sql,
      entries,
      entries.size(),
      (ps, entry) -> {
        String errorMessage = entry.getValue();
        // Truncate error message to 1000 characters to fit in database column
        String truncatedError = errorMessage != null && errorMessage.length() > 1000
          ? errorMessage.substring(0, 1000)
          : errorMessage;
        ps.setString(1, truncatedError);
        ps.setLong(2, entry.getKey());
      }
    );

    int totalUpdated = 0;
    for (int[] batchResult : updateCounts) {
      for (int count : batchResult) {
        totalUpdated += count;
      }
    }

    log.info("Batch updated ERROR status and error messages for {} files (affected {} records)",
      failures.size(), totalUpdated);

    return totalUpdated;
  }
}
