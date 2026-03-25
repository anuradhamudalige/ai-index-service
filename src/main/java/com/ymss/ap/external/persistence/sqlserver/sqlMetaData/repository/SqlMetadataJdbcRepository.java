package com.ymss.ap.external.persistence.sqlserver.sqlMetaData.repository;

import com.ymss.ap.external.persistence.sqlserver.sqlMetaData.entity.SqlMetadataEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * JPA repository for SqlMetadataEntity in SQL Server.
 */
@Repository
public interface SqlMetadataJdbcRepository extends JpaRepository<SqlMetadataEntity, Long> {
  /**
   * Find all sql_metadata records by status with pagination.
   *
   * @param status   the status to filter by
   * @param pageable pagination parameters
   * @return page of matching entities
   */
  Page<SqlMetadataEntity> findByStatus(String status, Pageable pageable);

  /**
   * Update the status and error message of a sql_metadata record.
   *
   * @param id           the id of the record
   * @param status       the new status
   * @param errorMessage the error message (can be null)
   */
  @Modifying
  @Query("UPDATE SqlMetadataEntity s SET s.status = :status, s.errorMessage = :errorMessage, s.updatedAt = CURRENT_TIMESTAMP WHERE s.id = :id")
  void updateStatus(@Param("id") Long id, @Param("status") String status, @Param("errorMessage") String errorMessage);
}
