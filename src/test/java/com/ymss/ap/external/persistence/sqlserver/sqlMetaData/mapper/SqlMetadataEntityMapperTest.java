package com.ymss.ap.external.persistence.sqlserver.sqlMetaData.mapper;

import com.ymss.ap.application.files.model.ProcessingStatus;
import com.ymss.ap.application.files.model.ReferencedObject;
import com.ymss.ap.application.files.model.SqlMetaData;
import com.ymss.ap.external.persistence.sqlserver.sqlMetaData.entity.SqlMetadataEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SqlMetadataEntityMapper - Unit Tests")
class SqlMetadataEntityMapperTest {

  @Test
  @DisplayName("toEntity serializes referenced objects and maps status")
  void toEntity_serializesReferencedObjects() {
    SqlMetaData model = SqlMetaData.builder()
      .fileMetadataId(5L)
      .entityType("TABLE")
      .entityName("orders")
      .status(ProcessingStatus.QUEUED)
      .referencedObjects(List.of(ReferencedObject.builder().name("dbo.customers").type("TABLE").build()))
      .build();

    SqlMetadataEntity entity = SqlMetadataEntityMapper.INSTANCE.toEntity(model);

    assertEquals(5L, entity.getFileMetadataId());
    assertEquals("TABLE", entity.getEntityType());
    assertNotNull(entity.getReferencedObjects());
    assertTrue(entity.getReferencedObjects().contains("dbo.customers"));
    assertEquals("QUEUED", entity.getStatus());
  }

  @Test
  @DisplayName("from deserializes referenced objects")
  void from_deserializesReferencedObjects() {
    SqlMetadataEntity entity = SqlMetadataEntity.builder()
      .fileMetadataId(6L)
      .entityName("orders")
      .status("ERROR")
      .referencedObjects("[{\"name\":\"dbo.t1\",\"type\":\"TABLE\"}]")
      .build();

    SqlMetaData model = SqlMetadataEntityMapper.INSTANCE.from(entity);

    assertEquals(6L, model.getFileMetadataId());
    assertEquals(ProcessingStatus.ERROR, model.getStatus());
    assertEquals(1, model.getReferencedObjects().size());
    assertEquals("dbo.t1", model.getReferencedObjects().getFirst().getName());
    assertEquals(entity.getReferencedObjects(), model.getReferencedObjectsText());
  }

  @Test
  @DisplayName("json conversion helpers handle empty and invalid values")
  void jsonConversionHelpers_handleEdgeCases() {
    assertEquals("", SqlMetadataEntityMapper.INSTANCE.referencedObjectsToJson(List.of()));
    assertTrue(SqlMetadataEntityMapper.INSTANCE.jsonToReferencedObjects("").isEmpty());
    assertTrue(SqlMetadataEntityMapper.INSTANCE.jsonToReferencedObjects("not-json").isEmpty());
  }
}

