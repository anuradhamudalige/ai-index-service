package com.ymss.ap.external.api.azure.openai;

import com.azure.ai.openai.OpenAIClient;
import com.azure.ai.openai.models.*;
import com.azure.core.exception.HttpResponseException;
import com.azure.core.exception.ResourceNotFoundException;
import com.azure.search.documents.SearchClient;
import com.azure.search.documents.indexes.SearchIndexClient;
import com.azure.search.documents.indexes.models.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ymss.ap.application.indexing.model.AiSearchField;
import com.ymss.ap.application.indexing.model.AiSearchIndex;
import com.ymss.ap.application.indexing.model.AiSearchSqlIndexDocument;
import com.ymss.ap.external.api.azure.openai.configuration.OpenAiConfiguration;
import com.ymss.ap.external.api.azure.openai.exception.OpenAiTimeoutException;
import com.ymss.ap.external.api.azure.openai.model.ChatCompletionResult;
import com.ymss.ap.external.api.azure.openai.utility.ChatResponseParser;
import com.ymss.ap.external.exceptions.ContentFilterException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeoutException;

/**
 * Implementation of OpenAI Provider using Azure OpenAI and Cognitive Search
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OpenAiApi implements OpenAiProvider {

  private final OpenAiConfiguration configuration;
  private final EmbeddingModel embeddingModel;
  private final OpenAIClient openAIClient;
  private final SearchIndexClient searchIndexClient;
  private final SearchClient searchClient;
  private final OpenAiRateLimiter openAiRateLimiter;
  private final OpenAiCircuitBreaker circuitBreaker;
  private final ObjectMapper objectMapper = new ObjectMapper();

  public List<Float> getEmbedding(String query) {
    log.debug("Retrieving embeddings for, query: {}", query);

    float[] embeddingArray = embeddingModel.embed(query);
    List<Float> embedding = new ArrayList<>(embeddingArray.length);
    for (float value : embeddingArray) {
      embedding.add(value);
    }
    return embedding;
  }

  /**
   * Calls Azure OpenAI chat completion with retry and custom ResponseParser.
   * The parser handles all parsing logic - OpenAiApi just calls parse().
   * Returns ChatCompletionResult with parsed response and metadata (token usage, finish reason).
   *
   * @param systemMessage    system prompt
   * @param prompt           user prompt
   * @param maxRetries       number of retries (nullable, default 3)
   * @param temperature      temperature for sampling (nullable, default 0.7)
   * @param frequencyPenalty frequency penalty (nullable, not set if null)
   * @param presencePenalty  presence penalty (nullable, not set if null)
   * @param topP             top-p sampling (nullable, not set if null)
   * @param maxTokens        max tokens for response (nullable, default from config)
   * @param parser           ResponseParser that handles parsing logic
   * @return ChatCompletionResult containing parsed response and metadata
   */
  @Override
  public <T> ChatCompletionResult<T> chatWithRetry(String systemMessage, String prompt, Integer maxRetries, Double temperature,
                                                   Double frequencyPenalty, Double presencePenalty, Double topP, Integer maxTokens, ChatResponseParser<T> parser) {
    // Check circuit breaker state before attempting request
    circuitBreaker.checkState();

    // Acquire OpenAI API slot before making the call
    try {
      openAiRateLimiter.acquireSlot();
      log.debug("Acquired OpenAI API slot. Available slots: {}, Queue length: {}",
        openAiRateLimiter.getAvailableSlots(), openAiRateLimiter.getQueueLength());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException("Interrupted while waiting for OpenAI API slot", e);
    }

    try {
      int attempt = 0;
      Exception lastException = null;
      int effectiveMaxRetries = (maxRetries != null) ? maxRetries : 3;
      double effectiveTemperature = (temperature != null) ? temperature : 0.7;

      while (attempt < effectiveMaxRetries) {
        try {
          String deploymentName = configuration.getChatModel();
          List<ChatRequestMessage> chatMessages = new ArrayList<>();
          chatMessages.add(new ChatRequestSystemMessage(systemMessage));
          chatMessages.add(new ChatRequestUserMessage(prompt));

          ChatCompletionsOptions options = new ChatCompletionsOptions(chatMessages)
            .setTemperature(effectiveTemperature);
          if (frequencyPenalty != null) options.setFrequencyPenalty(frequencyPenalty);
          if (presencePenalty != null) options.setPresencePenalty(presencePenalty);
          if (topP != null) options.setTopP(topP);
          if (maxTokens != null) options.setMaxTokens(maxTokens);

          ChatCompletions completions = openAIClient.getChatCompletions(deploymentName, options);
          if (completions.getChoices() != null && !completions.getChoices().isEmpty()) {
            ChatChoice choice = completions.getChoices().getFirst();
            if (choice.getMessage() != null && choice.getMessage().getContent() != null) {
              // Capture usage and finish reason BEFORE parsing
              CompletionsUsage usage = completions.getUsage();
              CompletionsFinishReason finishReason = choice.getFinishReason();
              String finishReasonStr = finishReason != null ? finishReason.toString() : null;

              // Check if response was filtered by content policy
              if ("content_filter".equalsIgnoreCase(finishReasonStr)) {
                log.error("Content filtered by Azure OpenAI (finish_reason=content_filter)");
                throw new ContentFilterException(
                  "Azure OpenAI filtered the content. This may be due to SQL commands, security-sensitive text, or policy violations. " +
                    "Consider chunking the content, removing sensitive keywords, or using sanitization.",
                  "content_filter",
                  "finish_reason_content_filter"
                );
              }

              // Check if response was truncated BEFORE attempting to parse
              if ("length".equalsIgnoreCase(finishReasonStr)) {
                log.warn("Response truncated (finish_reason=length) - Total tokens: {}, Prompt: {}, Completion: {}",
                  usage != null ? usage.getTotalTokens() : null,
                  usage != null ? usage.getPromptTokens() : null,
                  usage != null ? usage.getCompletionTokens() : null);

                // Return result with null parsedResult but with metadata
                return ChatCompletionResult.<T>builder()
                  .parsedResult(null)
                  .totalTokens(usage != null ? usage.getTotalTokens() : null)
                  .promptTokens(usage != null ? usage.getPromptTokens() : null)
                  .completionTokens(usage != null ? usage.getCompletionTokens() : null)
                  .finishReason(finishReasonStr)
                  .build();
              }

              // Parse the response only if not truncated
              T parsedResult = parser.parse(choice.getMessage().getContent());

              ChatCompletionResult<T> result = ChatCompletionResult.<T>builder()
                .parsedResult(parsedResult)
                .totalTokens(usage != null ? usage.getTotalTokens() : null)
                .promptTokens(usage != null ? usage.getPromptTokens() : null)
                .completionTokens(usage != null ? usage.getCompletionTokens() : null)
                .finishReason(finishReasonStr)
                .build();

              // Log token usage and finish reason
              log.info("OpenAI call completed - Total tokens: {}, Prompt: {}, Completion: {}, Finish reason: {}",
                result.getTotalTokens(), result.getPromptTokens(), result.getCompletionTokens(), result.getFinishReason());

              // Record success in circuit breaker
              circuitBreaker.recordSuccess();

              return result;
            }
          }
          throw new RuntimeException("Empty response from Azure OpenAI");
        } catch (HttpResponseException e) {
          // Handle Azure OpenAI content filtering errors - these should NOT be retried
          if (isContentFilterError(e)) {
            String filterDetails = extractContentFilterDetails(e);
            log.error("Content filtered by Azure OpenAI: {}", filterDetails);
            throw new ContentFilterException(
              "Azure OpenAI filtered the content. This may be due to SQL commands, security-sensitive text, or policy violations. " +
                "Consider chunking the content, removing sensitive keywords, or using sanitization.",
              "content_filter",
              filterDetails
            );
          }

          // Handle 429 rate limit errors with longer backoff
          if (is429RateLimitError(e)) {
            // Record 429 in circuit breaker
            circuitBreaker.record429RateLimit();

            lastException = e;
            attempt++;
            if (attempt < effectiveMaxRetries) {
              long waitTime = 60000; // Wait 60 seconds for rate limit errors
              log.warn("Rate limit exceeded (429) (attempt {}/{}), retrying in {}ms: {}",
                attempt, effectiveMaxRetries, waitTime, e.getMessage());
              try {
                Thread.sleep(waitTime);
              } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Interrupted during retry", ie);
              }
            }
          } else {
            // For other HTTP errors, use exponential backoff and record failure
            circuitBreaker.recordFailure();

            lastException = e;
            attempt++;
            if (attempt < effectiveMaxRetries) {
              long waitTime = (long) Math.pow(2, attempt) * 1000;
              log.warn("AI call failed (attempt {}/{}), retrying in {}ms: {}",
                attempt, effectiveMaxRetries, waitTime, e.getMessage());
              try {
                Thread.sleep(waitTime);
              } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Interrupted during retry", ie);
              }
            }
          }
        } catch (Exception e) {
          // Check if root cause is timeout - if so, don't retry (it will likely timeout again)
          if (isTimeoutException(e)) {
            // Record timeout as failure in circuit breaker
            circuitBreaker.recordFailure();

            long timeoutSeconds = configuration.getResponseTimeoutSeconds();
            log.error("Azure OpenAI request timed out after {} seconds. This typically means the request is too large. " +
              "Switching to chunked parsing strategy instead of retrying.", timeoutSeconds);
            throw new OpenAiTimeoutException(
              String.format("Azure OpenAI request timed out after %d seconds", timeoutSeconds),
              timeoutSeconds,
              e
            );
          }

          // For non-timeout errors, record failure and retry with exponential backoff
          circuitBreaker.recordFailure();

          lastException = e;
          attempt++;
          if (attempt < effectiveMaxRetries) {
            long waitTime = (long) Math.pow(2, attempt) * 1000;
            log.warn("AI call failed (attempt {}/{}), retrying in {}ms: {}",
              attempt, effectiveMaxRetries, waitTime, e.getMessage());
            try {
              Thread.sleep(waitTime);
            } catch (InterruptedException ie) {
              Thread.currentThread().interrupt();
              throw new RuntimeException("Interrupted during retry", ie);
            }
          }
        }
      }

      throw new RuntimeException("AI extraction failed after " + effectiveMaxRetries + " attempts", lastException);
    } finally {
      // Always release the slot, even if an exception occurred
      openAiRateLimiter.releaseSlot();
      log.debug("Released OpenAI API slot. Available slots: {}", openAiRateLimiter.getAvailableSlots());
    }
  }

  /**
   * Deletes an Azure AI index by name. Checks availability before deletion.
   *
   * @param indexName the name of the index to delete
   * @return true if deleted, false if not found
   * @throws RuntimeException if deletion fails
   */
  public boolean deleteIndex(final String indexName) {
    log.info("Attempting to delete index: {}", indexName);
    try {
      // Check if index exists
      Optional<SearchIndex> indexOpt = Optional.ofNullable(searchIndexClient.getIndex(indexName));
      if (indexOpt.isEmpty()) {
        log.warn("Index '{}' not found, cannot delete.", indexName);
        return false;
      }
      // Delete index
      searchIndexClient.deleteIndex(indexName);
      log.info("Index '{}' deleted successfully.", indexName);
      return true;
    } catch (Exception e) {
      log.error("Failed to delete index '{}': {}", indexName, e.getMessage());
      throw new RuntimeException("Failed to delete index: " + indexName, e);
    }
  }

  @Override
  public boolean buildIndex(AiSearchIndex request) {
    try {
      // Build fields
      List<SearchField> fields = new ArrayList<>();
      for (AiSearchField f : request.getFields()) {
        fields.add(buildSearchField(f));
      }

      // Build index
      SearchIndex index = new SearchIndex(request.getIndexName(), fields);

      // Vector search config
      if (request.getVectorSearch() != null) {
        var v = request.getVectorSearch();
        var hnsw = new HnswAlgorithmConfiguration(v.getAlgorithmName());
        if (v.getAlgorithmParameters() != null) {
          var params = new HnswParameters();
          if (v.getAlgorithmParameters().get("m") != null) params.setM((Integer) v.getAlgorithmParameters().get("m"));
          if (v.getAlgorithmParameters().get("efConstruction") != null)
            params.setEfConstruction((Integer) v.getAlgorithmParameters().get("efConstruction"));
          if (v.getAlgorithmParameters().get("efSearch") != null)
            params.setEfSearch((Integer) v.getAlgorithmParameters().get("efSearch"));
          if (v.getAlgorithmParameters().get("metric") != null)
            params.setMetric(VectorSearchAlgorithmMetric.fromString((String) v.getAlgorithmParameters().get("metric")));
          hnsw.setParameters(params);
        }
        var vectorSearch = new VectorSearch()
          .setAlgorithms(List.of(hnsw))
          .setProfiles(List.of(new VectorSearchProfile(v.getProfileName(), v.getAlgorithmName())));
        index.setVectorSearch(vectorSearch);
      }

      // Semantic search config
      if (request.getSemanticSearch() != null) {
        var s = request.getSemanticSearch();
        var semanticConfig = new SemanticConfiguration(
          s.getConfigName(),
          new SemanticPrioritizedFields()
            .setTitleField(new SemanticField(s.getTitleField()))
            .setContentFields(s.getContentFields().stream().map(SemanticField::new).toList())
            .setKeywordsFields(s.getKeywordsFields().stream().map(SemanticField::new).toList())
        );
        var semanticSearch = new SemanticSearch()
          .setConfigurations(List.of(semanticConfig));
        index.setSemanticSearch(semanticSearch);
      }

      searchIndexClient.createOrUpdateIndex(index);
      log.info("Index '{}' created/updated successfully.", request.getIndexName());
      return true;
    } catch (Exception e) {
      log.error("Failed to build index '{}': {}", request.getIndexName(), e.getMessage());
      return false;
    }
  }

  /**
   * Builds a SearchField from a Field definition.
   * Handles primitive types, collection types, and complex types with sub-fields.
   *
   * @param f the field definition
   * @return the configured SearchField for Azure Cognitive Search
   */
  private SearchField buildSearchField(AiSearchField f) {
    SearchFieldDataType dataType = SearchFieldDataType.fromString(f.getType());

    SearchField field = new SearchField(f.getName(), dataType);
    field.setKey(f.getKey());
    field.setSearchable(f.getSearchable());
    field.setFilterable(f.getFilterable());
    field.setFacetable(f.getFacetable());

    // Configure vector search if applicable
    if (f.getVectorDimensions() != null && f.getVectorProfile() != null) {
      field.setVectorSearchDimensions(f.getVectorDimensions());
      field.setVectorSearchProfileName(f.getVectorProfile());
    }

    // Build sub-fields for complex types
    if (f.getComplexType() && f.getSubFields() != null && !f.getSubFields().isEmpty()) {
      var subFields = f.getSubFields().stream().map(this::buildSearchField).toList();
      field.setFields(subFields);
      log.debug("Added complex field '{}' with {} sub-fields", f.getName(), subFields.size());
    }

    return field;
  }

  /**
   * Check if the HttpResponseException is a 429 rate limit error from Azure OpenAI.
   *
   * @param e the HttpResponseException
   * @return true if this is a 429 rate limit error
   */
  private boolean is429RateLimitError(HttpResponseException e) {
    if (e.getResponse() == null) {
      return false;
    }

    // Check HTTP status code
    if (e.getResponse().getStatusCode() == 429) {
      return true;
    }

    // Also check error message for rate limit indicators
    String message = e.getMessage();
    if (message != null && (message.contains("429") ||
      message.contains("NoCapacity") ||
      message.contains("rate limit") ||
      message.contains("Too Many Requests"))) {
      return true;
    }

    return false;
  }

  /**
   * Check if the HttpResponseException is a content filter error from Azure OpenAI.
   *
   * @param e the HttpResponseException
   * @return true if this is a content filter error
   */
  private boolean isContentFilterError(HttpResponseException e) {
    if (e.getResponse() == null || e.getResponse().getStatusCode() != 400) {
      return false;
    }

    try {
      String responseBody = e.getMessage();
      if (responseBody != null && responseBody.contains("content_filter")) {
        return true;
      }

      // Try parsing the response body if available
      Object body = e.getValue();
      if (body != null) {
        String bodyStr = body.toString();
        return bodyStr.contains("content_filter") || bodyStr.contains("ResponsibleAIPolicyViolation");
      }
    } catch (Exception ex) {
      log.debug("Failed to parse error response: {}", ex.getMessage());
    }

    return false;
  }

  /**
   * Extract content filter details from Azure OpenAI error response.
   *
   * @param e the HttpResponseException
   * @return filter details string (e.g., "jailbreak detected")
   */
  private String extractContentFilterDetails(HttpResponseException e) {
    try {
      String responseBody = e.getMessage();
      if (responseBody == null) {
        return "unknown_filter";
      }

      // Try to parse JSON from error message
      int jsonStart = responseBody.indexOf("{");
      if (jsonStart >= 0) {
        String jsonPart = responseBody.substring(jsonStart);
        JsonNode rootNode = objectMapper.readTree(jsonPart);

        // Check for jailbreak detection
        if (rootNode.has("error")) {
          JsonNode errorNode = rootNode.get("error");

          // Check innererror for content_filter_result
          if (errorNode.has("innererror")) {
            JsonNode innerError = errorNode.get("innererror");

            if (innerError.has("content_filter_result")) {
              JsonNode filterResult = innerError.get("content_filter_result");

              // Check each filter type
              if (filterResult.has("jailbreak")) {
                JsonNode jailbreak = filterResult.get("jailbreak");
                if (jailbreak.has("detected") && jailbreak.get("detected").asBoolean()) {
                  return "jailbreak_detected";
                }
              }

              if (filterResult.has("hate")) {
                JsonNode hate = filterResult.get("hate");
                if (hate.has("filtered") && hate.get("filtered").asBoolean()) {
                  return "hate_filtered_" + hate.get("severity").asText();
                }
              }

              if (filterResult.has("violence")) {
                JsonNode violence = filterResult.get("violence");
                if (violence.has("filtered") && violence.get("filtered").asBoolean()) {
                  return "violence_filtered_" + violence.get("severity").asText();
                }
              }

              if (filterResult.has("sexual")) {
                JsonNode sexual = filterResult.get("sexual");
                if (sexual.has("filtered") && sexual.get("filtered").asBoolean()) {
                  return "sexual_filtered_" + sexual.get("severity").asText();
                }
              }

              if (filterResult.has("self_harm")) {
                JsonNode selfHarm = filterResult.get("self_harm");
                if (selfHarm.has("filtered") && selfHarm.get("filtered").asBoolean()) {
                  return "self_harm_filtered_" + selfHarm.get("severity").asText();
                }
              }
            }
          }

          // Fallback: check error code
          if (errorNode.has("code")) {
            return errorNode.get("code").asText();
          }
        }
      }
    } catch (Exception ex) {
      log.warn("Failed to extract detailed filter information: {}", ex.getMessage());
    }

    return "content_filter_unknown";
  }

  /**
   * Check if exception is a timeout exception.
   * Checks the exception and its causes for TimeoutException.
   */
  private boolean isTimeoutException(Throwable e) {
    Throwable current = e;
    while (current != null) {
      if (current instanceof TimeoutException) {
        return true;
      }
      // Also check for Azure SDK's timeout message pattern
      if (current.getMessage() != null &&
        current.getMessage().contains("timed out after") &&
        current.getMessage().contains("milliseconds")) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }

  /**
   * Validate that an Azure AI Search index exists.
   *
   * @param indexName the name of the index to validate
   * @return true if the index exists, false otherwise
   */
  @Override
  public boolean validateIndexExists(String indexName) {
    log.debug("Validating if index '{}' exists", indexName);
    try {
      SearchIndex index = searchIndexClient.getIndex(indexName);
      log.info("Index '{}' exists and is accessible", indexName);
      return index != null;
    } catch (ResourceNotFoundException e) {
      log.warn("Index '{}' not found", indexName);
      return false;
    } catch (Exception e) {
      log.error("Error validating index '{}': {}", indexName, e.getMessage());
      throw new RuntimeException("Failed to validate index: " + indexName, e);
    }
  }

  /**
   * Upload documents to an Azure AI Search index.
   * Uses rate limiting and circuit breaker for resilience.
   *
   * @param indexName the name of the index to upload documents to
   * @param documents the list of documents to upload
   * @throws RuntimeException if upload fails
   */
  @Override
  public void uploadDocuments(String indexName, List<AiSearchSqlIndexDocument> documents) {
    if (documents == null || documents.isEmpty()) {
      log.warn("No documents to upload to index '{}'", indexName);
      return;
    }

    log.info("Uploading {} documents to index '{}'", documents.size(), indexName);

    // Check circuit breaker state
    circuitBreaker.checkState();

    // Acquire rate limiter slot
    try {
      openAiRateLimiter.acquireSlot();
      log.debug("Acquired rate limiter slot for document upload. Available slots: {}",
        openAiRateLimiter.getAvailableSlots());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException("Interrupted while waiting for rate limiter slot", e);
    }

    try {

      // Upload documents in batch
      var uploadResult = searchClient.uploadDocuments(documents);

      // Check results
      boolean hasFailures = uploadResult.getResults().stream()
        .anyMatch(result -> !result.isSucceeded());

      if (hasFailures) {
        long failureCount = uploadResult.getResults().stream()
          .filter(result -> !result.isSucceeded())
          .count();
        log.error("Failed to upload {} out of {} documents to index '{}'",
          failureCount, documents.size(), indexName);

        // Log individual failures
        uploadResult.getResults().stream()
          .filter(result -> !result.isSucceeded())
          .forEach(result -> log.error("Document upload failed - Key: {}, Status: {}, ErrorMessage: {}",
            result.getKey(), result.getStatusCode(), result.getErrorMessage()));

        circuitBreaker.recordFailure();
        throw new RuntimeException(String.format("Failed to upload %d documents to index '%s'",
          failureCount, indexName));
      }

      log.info("Successfully uploaded {} documents to index '{}'", documents.size(), indexName);
      circuitBreaker.recordSuccess();

    } catch (Exception e) {
      log.error("Error uploading documents to index '{}': {}", indexName, e.getMessage(), e);
      circuitBreaker.recordFailure();
      throw new RuntimeException("Failed to upload documents to index: " + indexName, e);
    } finally {
      openAiRateLimiter.releaseSlot();
    }
  }
}
