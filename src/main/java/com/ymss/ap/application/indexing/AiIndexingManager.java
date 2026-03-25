package com.ymss.ap.application.indexing;

import com.ymss.ap.application.indexing.model.AiSearchIndex;
import com.ymss.ap.external.api.azure.openai.OpenAiProvider;
import com.ymss.ap.presentation.model.IndexOperationResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiIndexingManager implements AiIndexingService {
  private final OpenAiProvider openAiProvider;

  /**
   * Delete an Azure AI index by name.
   *
   * @param indexName the name of the index
   * @return IndexOperationResult indicating outcome
   */
  @Override
  public IndexOperationResult deleteIndex(final String indexName) {
    log.info("Deleting index: {}", indexName);
    try {
      boolean deleted = openAiProvider.deleteIndex(indexName);
      if (deleted) {
        return new IndexOperationResult("SUCCESS", "Index '" + indexName + "' deleted successfully.");
      } else {
        return new IndexOperationResult("NOT_FOUND", "Index '" + indexName + "' not found.");
      }
    } catch (Exception e) {
      log.error("Error deleting index '{}': {}", indexName, e.getMessage());
      return new IndexOperationResult("ERROR", "Failed to delete index: " + e.getMessage());
    }
  }

  /**
   * Build an Azure AI index by name.
   *
   * @param request the request object containing index details
   * @return IndexOperationResult indicating outcome
   */
  @Override
  public IndexOperationResult createIndex(final AiSearchIndex request) {
    log.info("Building index: {}", request.getIndexName());
    try {
      boolean built = openAiProvider.buildIndex(request);
      if (built) {
        return new IndexOperationResult("SUCCESS", "Index '" + request.getIndexName() + "' built successfully.");
      } else {
        return new IndexOperationResult("ERROR", "Index '" + request.getIndexName() + "' could not be built.");
      }
    } catch (Exception e) {
      log.error("Error building index '{}': {}", request.getIndexName(), e.getMessage());
      return new IndexOperationResult("ERROR", "Failed to build index: " + e.getMessage());
    }
  }
}
