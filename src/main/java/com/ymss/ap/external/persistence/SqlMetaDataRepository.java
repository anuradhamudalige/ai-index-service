package com.ymss.ap.external.persistence;

import com.ymss.ap.application.files.model.ProcessingStatus;
import com.ymss.ap.application.files.model.SqlMetaData;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface SqlMetaDataRepository {
  void saveAll(List<SqlMetaData> sqlMetaDataList);

  List<SqlMetaData> findByFileMetadataId(Long fileMetadataId);

  /**
   * Find sql_metadata records by status with pagination support.
   *
   * @param status   the processing status to filter by
   * @param pageable pagination parameters
   * @return page of sql_metadata records matching the status
   */
  Page<SqlMetaData> findByStatus(ProcessingStatus status, Pageable pageable);

  /**
   * Update the status of a sql_metadata record.
   *
   * @param id           the id of the record to update
   * @param status       the new status
   * @param errorMessage the error message (can be null)
   */
  void updateStatus(Long id, ProcessingStatus status, String errorMessage);
}

