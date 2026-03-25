package com.ymss.ap.presentation.mapper;

import com.ymss.ap.application.files.model.FileMetaData;
import com.ymss.ap.swagger.model.FileMetadataDto;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.factory.Mappers;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Mapper
public interface FileMetadataResponseMapper {
  FileMetadataResponseMapper INSTANCE = Mappers.getMapper(FileMetadataResponseMapper.class);

  @Mapping(target = "lastModified", source = "lastModified", qualifiedByName = "instantToOffsetDateTime")
  FileMetadataDto from(FileMetaData fileMetaData);

  @Named("instantToOffsetDateTime")
  static OffsetDateTime instantToOffsetDateTime(Instant value) {
    return value == null ? null : OffsetDateTime.ofInstant(value, ZoneOffset.UTC);
  }
}
