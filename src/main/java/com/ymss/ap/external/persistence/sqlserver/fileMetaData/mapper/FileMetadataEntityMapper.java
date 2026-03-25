package com.ymss.ap.external.persistence.sqlserver.fileMetaData.mapper;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.external.persistence.sqlserver.fileMetaData.entity.FileMetadataEntity;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

/**
 * MapStruct mapper for converting between FileMetaData (domain model) and FileMetadataEntity (JPA entity).
 */
@Mapper
public interface FileMetadataEntityMapper {
  FileMetadataEntityMapper INSTANCE = Mappers.getMapper(FileMetadataEntityMapper.class);

  FileMetaData from(FileMetadataEntity entity);

  FileMetadataEntity toEntity(FileMetaData model);
}
