package com.ymss.ap.presentation.mapper;

import com.ymss.ap.application.indexing.model.AiSearchField;
import com.ymss.ap.application.indexing.model.AiSearchIndex;
import com.ymss.ap.swagger.model.CreateIndexField;
import com.ymss.ap.swagger.model.CreateIndexRequest;
import com.ymss.ap.swagger.model.SemanticSearchConfig;
import com.ymss.ap.swagger.model.VectorSearchConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AiIndexMapper - Unit Tests")
class AiIndexMapperTest {

  @Test
  @DisplayName("from maps request payload including nested fields and search configs")
  void from_mapsRequestToAiSearchIndex() {
    CreateIndexField idField = new CreateIndexField()
      .name("id")
      .type("Edm.String")
      .key(true)
      .searchable(false)
      .filterable(true);

    CreateIndexField complexField = new CreateIndexField()
      .name("metadata")
      .type("Collection(Edm.ComplexType)")
      .subFields(List.of(new CreateIndexField().name("owner").type("Edm.String")));

    VectorSearchConfig vectorSearch = new VectorSearchConfig()
      .profileName("default-vector")
      .algorithmName("hnsw")
      .algorithmParameters(Map.of("m", 16))
      .dimensions(1536);

    SemanticSearchConfig semanticSearch = new SemanticSearchConfig()
      .configName("semantic-default")
      .titleField("title")
      .contentFields(List.of("content"))
      .keywordsFields(List.of("tags"));

    CreateIndexRequest request = new CreateIndexRequest()
      .indexName("sql-index")
      .fields(List.of(idField, complexField))
      .vectorSearch(vectorSearch)
      .semanticSearch(semanticSearch);

    AiSearchIndex result = AiIndexMapper.INSTANCE.from(request);

    assertNotNull(result);
    assertEquals("sql-index", result.getIndexName());
    assertNotNull(result.getVectorSearch());
    assertEquals("default-vector", result.getVectorSearch().getProfileName());
    assertEquals("hnsw", result.getVectorSearch().getAlgorithmName());
    assertEquals(16, result.getVectorSearch().getAlgorithmParameters().get("m"));
    assertEquals(1536, result.getVectorSearch().getDimensions());

    assertNotNull(result.getSemanticSearch());
    assertEquals("semantic-default", result.getSemanticSearch().getConfigName());
    assertEquals("title", result.getSemanticSearch().getTitleField());
    assertEquals(List.of("content"), result.getSemanticSearch().getContentFields());
    assertEquals(List.of("tags"), result.getSemanticSearch().getKeywordsFields());

    assertEquals(2, result.getFields().size());

    AiSearchField primitive = result.getFields().getFirst();
    assertEquals("id", primitive.getName());
    assertFalse(primitive.getCollection());
    assertFalse(primitive.getComplexType());

    AiSearchField complex = result.getFields().get(1);
    assertEquals("metadata", complex.getName());
    assertTrue(complex.getCollection());
    assertTrue(complex.getComplexType());
    assertNotNull(complex.getSubFields());
    assertEquals("owner", complex.getSubFields().getFirst().getName());
  }

  @Test
  @DisplayName("fromCreateIndexField returns null when source field is null")
  void fromCreateIndexField_whenNull_returnsNull() {
    assertNull(AiIndexMapper.INSTANCE.fromCreateIndexField(null));
  }

  @Test
  @DisplayName("isCollection handles nulls and collection type pattern")
  void isCollection_handlesNullAndPatternMatching() {
    assertFalse(AiIndexMapper.INSTANCE.isCollection(null));
    assertFalse(AiIndexMapper.INSTANCE.isCollection(new CreateIndexField()));
    assertTrue(AiIndexMapper.INSTANCE.isCollection(new CreateIndexField().type("Collection(Edm.String)")));
    assertFalse(AiIndexMapper.INSTANCE.isCollection(new CreateIndexField().type("Edm.String")));
  }

  @Test
  @DisplayName("isComplexType handles nulls and complex type pattern")
  void isComplexType_handlesNullAndPatternMatching() {
    assertFalse(AiIndexMapper.INSTANCE.isComplexType(null));
    assertFalse(AiIndexMapper.INSTANCE.isComplexType(new CreateIndexField()));
    assertTrue(AiIndexMapper.INSTANCE.isComplexType(new CreateIndexField().type("Edm.ComplexType")));
    assertTrue(AiIndexMapper.INSTANCE.isComplexType(new CreateIndexField().type("Collection(Edm.ComplexType)")));
    assertFalse(AiIndexMapper.INSTANCE.isComplexType(new CreateIndexField().type("Edm.Int32")));
  }
}

