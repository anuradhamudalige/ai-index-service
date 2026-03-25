package com.ymss.ap.external.api.azure.openai;

import com.ymss.ap.application.indexing.model.AiSearchIndex;
import com.ymss.ap.application.indexing.model.AiSearchSqlIndexDocument;
import com.ymss.ap.external.api.azure.openai.model.ChatCompletionResult;
import com.ymss.ap.external.api.azure.openai.utility.ChatResponseParser;

import java.util.List;

/**
 * Provider interface for Azure OpenAI operations
 */
public interface OpenAiProvider {
  /**
   * Get embedding vector for a given query string.
   *
   * @param query the input string
   * @return list of floats representing the embedding
   */
  List<Float> getEmbedding(String query);

  /**
   * Chat with the model with retry logic using custom ResponseParser.
   * Allows consumers to provide custom parsing logic for complex types like List&lt;MyClass&gt;
   * Returns ChatCompletionResult wrapping the parsed response plus token usage and finish reason metadata.
   *
   * @param systemMessage    system prompt
   * @param prompt           user prompt
   * @param maxRetries       number of retries
   * @param temperature      temperature for model
   * @param frequencyPenalty frequency penalty for model
   * @param presencePenalty  presence penalty for model
   * @param topP             top P value for model
   * @param maxTokens        max tokens for the response
   * @param parser           custom ResponseParser function to parse the response
   * @param <T>              the type parameter
   * @return ChatCompletionResult containing parsed response and metadata (tokens, finish reason)
   */
  <T> ChatCompletionResult<T> chatWithRetry(String systemMessage, String prompt, Integer maxRetries, Double temperature, Double frequencyPenalty, Double presencePenalty, Double topP, Integer maxTokens, ChatResponseParser<T> parser);

  /**
   * Delete an Azure AI index by name.
   *
   * @param indexName the name of the index
   * @return true if deleted, false if not found
   */
  boolean deleteIndex(String indexName);

  /**
   * Build an Azure AI index by payload.
   *
   * @param request the index creation request
   * @return true if built successfully
   */
  boolean buildIndex(AiSearchIndex request);

  /**
   * Validate that an Azure AI Search index exists.
   *
   * @param indexName the name of the index to validate
   * @return true if the index exists, false otherwise
   */
  boolean validateIndexExists(String indexName);

  /**
   * Upload documents to an Azure AI Search index.
   *
   * @param indexName the name of the index to upload documents to
   * @param documents the list of documents to upload
   */
  void uploadDocuments(String indexName, List<AiSearchSqlIndexDocument> documents);
}
