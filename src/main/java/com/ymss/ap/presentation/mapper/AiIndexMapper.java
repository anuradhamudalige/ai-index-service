package com.ymss.ap.presentation.mapper;

import com.ymss.ap.application.indexing.model.AiSearchField;
import com.ymss.ap.application.indexing.model.AiSearchIndex;
import com.ymss.ap.swagger.model.CreateIndexField;
import com.ymss.ap.swagger.model.CreateIndexRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.factory.Mappers;

/**
 * MapStruct mapper for converting CreateIndexRequest from Swagger to internal AiIndex model.
 * Handles special logic for detecting and parsing complex types and collections from type field.
 */
@Mapper(componentModel = "spring")
public interface AiIndexMapper {
  AiIndexMapper INSTANCE = Mappers.getMapper(AiIndexMapper.class);

  AiSearchIndex from(CreateIndexRequest request);

  @Mapping(target = "collection", source = ".", qualifiedByName = "isCollection")
  @Mapping(target = "complexType", source = ".", qualifiedByName = "isComplexType")
  AiSearchField fromCreateIndexField(CreateIndexField field);

  /**
   * Determines if a field is a collection type.
   * Type format: "Collection(Edm.String)" or "Collection(Edm.ComplexType)"
   *
   * @param field the CreateIndexField to check
   * @return true if field type is a collection
   */
  @Named("isCollection")
  default boolean isCollection(CreateIndexField field) {
    if (field == null || field.getType() == null) {
      return false;
    }
    return field.getType().startsWith("Collection(");
  }

  /**
   * Determines if a field is a complex type.
   * Type format: "Edm.ComplexType" or "Collection(Edm.ComplexType)"
   *
   * @param field the CreateIndexField to check
   * @return true if field type is complex
   */
  @Named("isComplexType")
  default boolean isComplexType(CreateIndexField field) {
    if (field == null || field.getType() == null) {
      return false;
    }
    return field.getType().contains("ComplexType");
  }

}
