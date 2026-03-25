package com.ymss.ap.external.persistence.sqlserver.sqlMetaData.mapper;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.ymss.ap.application.files.model.ReferencedObject;
import com.ymss.ap.application.files.model.SqlMetaData;
import com.ymss.ap.external.persistence.sqlserver.sqlMetaData.entity.SqlMetadataEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.mapstruct.factory.Mappers;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/**
 * MapStruct mapper for converting between SqlMetaData (domain model) and SqlMetadataEntity (JPA entity).
 * Handles custom conversion of List<ReferencedObject> to/from JSON string for database storage.
 */
@Mapper(componentModel = "spring")
public interface SqlMetadataEntityMapper {
  SqlMetadataEntityMapper INSTANCE = Mappers.getMapper(SqlMetadataEntityMapper.class);
  Gson gson = new Gson();

  /**
   * Convert SqlMetaData (domain model) to SqlMetadataEntity (JPA entity).
   * Automatically converts List<ReferencedObject> to JSON string using custom method.
   */
  @Mapping(target = "referencedObjects", source = "referencedObjects", qualifiedByName = "referencedObjectsToJson")
  @Mapping(target = "schema", ignore = true)
  SqlMetadataEntity toEntity(SqlMetaData model);

  /**
   * Convert SqlMetadataEntity (JPA entity) to SqlMetaData (domain model).
   * Automatically converts JSON string to List<ReferencedObject> using custom method.
   */
  @Mapping(target = "referencedObjectsText", source = "referencedObjects")
  @Mapping(target = "referencedObjects", source = "referencedObjects", qualifiedByName = "jsonToReferencedObjects")
  SqlMetaData from(SqlMetadataEntity entity);

  /**
   * Convert List<ReferencedObject> to JSON string.
   * Used by toEntity mapping to serialize referenced objects for database storage.
   */
  @Named("referencedObjectsToJson")
  default String referencedObjectsToJson(List<ReferencedObject> referencedObjects) {
    if (referencedObjects == null || referencedObjects.isEmpty()) {
      return "";
    }
    try {
      return gson.toJson(referencedObjects);
    } catch (Exception e) {
      System.err.println("Error converting List<ReferencedObject> to JSON string: " + e.getMessage());
      return "";
    }
  }

  /**
   * Convert JSON string to List<ReferencedObject>.
   * Used by from mapping to deserialize referenced objects from database.
   */
  @Named("jsonToReferencedObjects")
  default List<ReferencedObject> jsonToReferencedObjects(String jsonString) {
    if (jsonString == null || jsonString.isEmpty()) {
      return new ArrayList<>();
    }
    try {
      Type listType = new TypeToken<ArrayList<ReferencedObject>>() {
      }.getType();
      return gson.fromJson(jsonString, listType);
    } catch (Exception e) {
      System.err.println("Error converting JSON string to List<ReferencedObject>: " + e.getMessage());
      return new ArrayList<>();
    }
  }
}
