package com.ymss.ap.external.persistence.sqlserver.sqlMetaData;

import com.ymss.ap.application.files.model.ProcessingStatus;
import com.ymss.ap.application.files.model.SqlMetaData;
import com.ymss.ap.external.persistence.SqlMetaDataRepository;
import com.ymss.ap.external.persistence.sqlserver.sqlMetaData.entity.SqlMetadataEntity;
import com.ymss.ap.external.persistence.sqlserver.sqlMetaData.mapper.SqlMetadataEntityMapper;
import com.ymss.ap.external.persistence.sqlserver.sqlMetaData.repository.SqlMetadataJdbcRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * SQL Server implementation of SqlMetaDataRepository.
 */
@Service
@RequiredArgsConstructor
public class SqlMetaDataSqlServerRepository implements SqlMetaDataRepository {
  private final SqlMetadataJdbcRepository sqlMetadataJdbcRepository;

  @Override
  public void saveAll(List<SqlMetaData> sqlMetaDataList) {
    List<SqlMetadataEntity> entities = sqlMetaDataList.stream()
      .map(SqlMetadataEntityMapper.INSTANCE::toEntity)
      .collect(Collectors.toList());
    sqlMetadataJdbcRepository.saveAll(entities);
  }

  @Override
  public List<SqlMetaData> findByFileMetadataId(Long fileMetadataId) {
    return sqlMetadataJdbcRepository.findAll().stream()
      .filter(e -> e.getFileMetadataId().equals(fileMetadataId))
      .map(SqlMetadataEntityMapper.INSTANCE::from)
      .collect(Collectors.toList());
  }

  @Override
  public Page<SqlMetaData> findByStatus(ProcessingStatus status, Pageable pageable) {
    Page<SqlMetadataEntity> entities = sqlMetadataJdbcRepository.findByStatus(status.name(), pageable);
    return entities.map(SqlMetadataEntityMapper.INSTANCE::from);
  }

  @Override
  @Transactional
  public void updateStatus(Long id, ProcessingStatus status, String errorMessage) {
    sqlMetadataJdbcRepository.updateStatus(id, status.name(), errorMessage);
  }
}
