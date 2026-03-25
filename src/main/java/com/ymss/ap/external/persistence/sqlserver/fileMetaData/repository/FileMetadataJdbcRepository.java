package com.ymss.ap.external.persistence.sqlserver.fileMetaData.repository;

import com.ymss.ap.external.persistence.sqlserver.fileMetaData.entity.FileMetadataEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * JPA repository for FileMetadataEntity in SQL Server.
 */
@Repository
public interface FileMetadataJdbcRepository extends JpaRepository<FileMetadataEntity, Long> {
  List<FileMetadataEntity> findByStatusNotIn(List<String> statuses);

  List<FileMetadataEntity> findByStatusAndRetryCountLessThan(String status, Integer maxRetries);
}
