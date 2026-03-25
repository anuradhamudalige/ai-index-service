package com.ymss.ap.external.persistence.sqlserver.fileMetaData;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.external.persistence.FileMetaDataRepository;
import com.ymss.ap.external.persistence.sqlserver.fileMetaData.entity.FileMetadataEntity;
import com.ymss.ap.external.persistence.sqlserver.fileMetaData.mapper.FileMetadataEntityMapper;
import com.ymss.ap.external.persistence.sqlserver.fileMetaData.repository.FileMetadataJdbcRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * SQL Server implementation of FileMetaDataRepository.
 */
@Service
@RequiredArgsConstructor
public class FileMetaDataSqlServerRepository implements FileMetaDataRepository {
  private final FileMetadataJdbcRepository fileMetadataJdbcRepository;

  @Override
  public Optional<FileMetaData> findById(Long id) {
    return fileMetadataJdbcRepository.findById(id)
      .map(FileMetadataEntityMapper.INSTANCE::from);
  }

  @Override
  public void saveAll(List<FileMetaData> fileMetaDataList) {
    List<FileMetadataEntity> entities = fileMetaDataList.stream()
      .map(FileMetadataEntityMapper.INSTANCE::toEntity)
      .toList();
    fileMetadataJdbcRepository.saveAll(entities);
  }

  @Override
  public List<FileMetaData> findAll() {
    return fileMetadataJdbcRepository.findAll().stream()
      .map(FileMetadataEntityMapper.INSTANCE::from)
      .toList();
  }

  @Override
  public List<FileMetaData> findByStatusNotIn(List<String> statuses) {
    return fileMetadataJdbcRepository.findByStatusNotIn(statuses).stream()
      .map(FileMetadataEntityMapper.INSTANCE::from)
      .toList();
  }

  @Override
  public void updateStatus(Long id, String status) {
    fileMetadataJdbcRepository.findById(id).ifPresent(entity -> {
      entity.setStatus(status);
      fileMetadataJdbcRepository.save(entity);
    });
  }

  @Override
  public List<FileMetaData> findByStatusAndRetryCountLessThan(String status, Integer maxRetries) {
    return fileMetadataJdbcRepository.findByStatusAndRetryCountLessThan(status, maxRetries).stream()
      .map(FileMetadataEntityMapper.INSTANCE::from)
      .toList();
  }

  @Override
  public void updateStatusAndError(Long id, String status, String errorMessage, Integer retryCount) {
    fileMetadataJdbcRepository.findById(id).ifPresent(entity -> {
      entity.setStatus(status);
      entity.setErrorMessage(errorMessage);
      entity.setRetryCount(retryCount);
      fileMetadataJdbcRepository.save(entity);
    });
  }
}
