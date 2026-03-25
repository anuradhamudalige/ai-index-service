package com.ymss.ap.application.indexing;

import com.ymss.ap.application.indexing.model.AiSearchIndex;
import com.ymss.ap.presentation.model.IndexOperationResult;

/**
 * Service interface for AI Indexing operations, to be used by controllers.
 */
public interface AiIndexingService {
  /**
   * Delete an Azure AI index by name.
   *
   * @param indexName the name of the index
   * @return IndexOperationResult indicating outcome
   */
  IndexOperationResult deleteIndex(String indexName);

  /**
   * Build an Azure AI index by payload.
   *
   * @param request the index creation request
   * @return IndexOperationResult indicating outcome
   */
  IndexOperationResult createIndex(AiSearchIndex request);
}
