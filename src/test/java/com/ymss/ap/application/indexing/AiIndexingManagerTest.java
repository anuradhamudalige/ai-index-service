package com.ymss.ap.application.indexing;

import com.ymss.ap.application.indexing.model.AiSearchIndex;
import com.ymss.ap.external.api.azure.openai.OpenAiProvider;
import com.ymss.ap.presentation.model.IndexOperationResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("AiIndexingManager - Unit Tests")
class AiIndexingManagerTest {

  @Mock
  private OpenAiProvider openAiProvider;

  @InjectMocks
  private AiIndexingManager aiIndexingManager;

  @Test
  @DisplayName("deleteIndex returns SUCCESS when provider deletes index")
  void deleteIndex_whenDeleted_returnsSuccess() {
    when(openAiProvider.deleteIndex("ai-index")).thenReturn(true);

    IndexOperationResult result = aiIndexingManager.deleteIndex("ai-index");

    assertEquals("SUCCESS", result.getStatus());
    assertEquals("Index 'ai-index' deleted successfully.", result.getMessage());
  }

  @Test
  @DisplayName("deleteIndex returns NOT_FOUND when index is missing")
  void deleteIndex_whenMissing_returnsNotFound() {
    when(openAiProvider.deleteIndex("ai-index")).thenReturn(false);

    IndexOperationResult result = aiIndexingManager.deleteIndex("ai-index");

    assertEquals("NOT_FOUND", result.getStatus());
    assertEquals("Index 'ai-index' not found.", result.getMessage());
  }

  @Test
  @DisplayName("deleteIndex returns ERROR when provider throws")
  void deleteIndex_whenException_returnsError() {
    when(openAiProvider.deleteIndex("ai-index")).thenThrow(new RuntimeException("network timeout"));

    IndexOperationResult result = aiIndexingManager.deleteIndex("ai-index");

    assertEquals("ERROR", result.getStatus());
    assertEquals("Failed to delete index: network timeout", result.getMessage());
  }

  @Test
  @DisplayName("createIndex returns SUCCESS when provider builds index")
  void createIndex_whenBuilt_returnsSuccess() {
    AiSearchIndex request = new AiSearchIndex();
    request.setIndexName("sql-index");
    when(openAiProvider.buildIndex(request)).thenReturn(true);

    IndexOperationResult result = aiIndexingManager.createIndex(request);

    assertEquals("SUCCESS", result.getStatus());
    assertEquals("Index 'sql-index' built successfully.", result.getMessage());
  }

  @Test
  @DisplayName("createIndex returns ERROR when provider reports build failure")
  void createIndex_whenNotBuilt_returnsError() {
    AiSearchIndex request = new AiSearchIndex();
    request.setIndexName("sql-index");
    when(openAiProvider.buildIndex(request)).thenReturn(false);

    IndexOperationResult result = aiIndexingManager.createIndex(request);

    assertEquals("ERROR", result.getStatus());
    assertEquals("Index 'sql-index' could not be built.", result.getMessage());
  }

  @Test
  @DisplayName("createIndex returns ERROR when provider throws")
  void createIndex_whenException_returnsError() {
    AiSearchIndex request = new AiSearchIndex();
    request.setIndexName("sql-index");
    when(openAiProvider.buildIndex(request)).thenThrow(new RuntimeException("build failed"));

    IndexOperationResult result = aiIndexingManager.createIndex(request);

    assertEquals("ERROR", result.getStatus());
    assertEquals("Failed to build index: build failed", result.getMessage());
  }
}

