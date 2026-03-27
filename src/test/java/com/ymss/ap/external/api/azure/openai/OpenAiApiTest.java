package com.ymss.ap.external.api.azure.openai;

import com.azure.ai.openai.OpenAIClient;
import com.azure.ai.openai.models.*;
import com.azure.core.exception.HttpResponseException;
import com.azure.core.exception.ResourceNotFoundException;
import com.azure.core.http.HttpResponse;
import com.azure.search.documents.SearchClient;
import com.azure.search.documents.indexes.SearchIndexClient;
import com.azure.search.documents.indexes.models.SearchIndex;
import com.azure.search.documents.models.IndexDocumentsResult;
import com.azure.search.documents.models.IndexingResult;
import com.ymss.ap.application.indexing.model.*;
import com.ymss.ap.external.api.azure.openai.configuration.OpenAiConfiguration;
import com.ymss.ap.external.api.azure.openai.exception.OpenAiTimeoutException;
import com.ymss.ap.external.api.azure.openai.utility.ChatResponseParser;
import com.ymss.ap.external.exceptions.ContentFilterException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OpenAiApi - Unit Tests")
class OpenAiApiTest {

  @Mock
  private OpenAiConfiguration configuration;
  @Mock
  private EmbeddingModel embeddingModel;
  @Mock
  private OpenAIClient openAIClient;
  @Mock
  private SearchIndexClient searchIndexClient;
  @Mock
  private SearchClient searchClient;
  @Mock
  private OpenAiRateLimiter openAiRateLimiter;
  @Mock
  private OpenAiCircuitBreaker circuitBreaker;

  private OpenAiApi openAiApi;

  @SuppressWarnings("unchecked")
  private static ChatResponseParser<String> mockParser() {
    return mock(ChatResponseParser.class);
  }

  @BeforeEach
  void setUp() {
    openAiApi = new OpenAiApi(
      configuration,
      embeddingModel,
      openAIClient,
      searchIndexClient,
      searchClient,
      openAiRateLimiter,
      circuitBreaker
    );
  }

  @Test
  @DisplayName("getEmbedding maps primitive float array to boxed list")
  void getEmbedding_returnsBoxedFloatList() {
    when(embeddingModel.embed("hello")).thenReturn(new float[]{1.5f, 2.5f});

    List<Float> result = openAiApi.getEmbedding("hello");

    assertEquals(List.of(1.5f, 2.5f), result);
  }

  @Test
  @DisplayName("chatWithRetry returns parsed result and records success")
  void chatWithRetry_onSuccess_returnsMetadataAndRecordsSuccess() throws InterruptedException {
    when(configuration.getChatModel()).thenReturn("chat-model");
    doNothing().when(openAiRateLimiter).acquireSlot();

    ChatResponseParser<String> parser = mockParser();
    when(parser.parse("{\"ok\":true}")).thenReturn("parsed");

    ChatCompletions completions = mock(ChatCompletions.class);
    ChatChoice choice = mock(ChatChoice.class);
    ChatResponseMessage message = mock(ChatResponseMessage.class);
    CompletionsUsage usage = mock(CompletionsUsage.class);

    when(message.getContent()).thenReturn("{\"ok\":true}");
    when(choice.getMessage()).thenReturn(message);
    when(choice.getFinishReason()).thenReturn(CompletionsFinishReason.STOPPED);
    when(completions.getChoices()).thenReturn(List.of(choice));
    when(completions.getUsage()).thenReturn(usage);
    when(usage.getTotalTokens()).thenReturn(30);
    when(usage.getPromptTokens()).thenReturn(10);
    when(usage.getCompletionTokens()).thenReturn(20);

    when(openAIClient.getChatCompletions(anyString(), any(ChatCompletionsOptions.class))).thenReturn(completions);

    var result = openAiApi.chatWithRetry("sys", "prompt", 1, 0.3, null, null, null, 200, parser);

    assertEquals("parsed", result.getParsedResult());
    assertEquals(30, result.getTotalTokens());
    assertEquals("stop", result.getFinishReason().toLowerCase());

    verify(circuitBreaker).checkState();
    verify(circuitBreaker).recordSuccess();
    verify(openAiRateLimiter).releaseSlot();
  }

  @Test
  @DisplayName("chatWithRetry throws content filter exception when finish reason is content_filter")
  void chatWithRetry_whenFinishReasonContentFilter_throws() throws InterruptedException {
    when(configuration.getChatModel()).thenReturn("chat-model");
    doNothing().when(openAiRateLimiter).acquireSlot();

    ChatResponseParser<String> parser = mockParser();

    ChatCompletions completions = mock(ChatCompletions.class);
    ChatChoice choice = mock(ChatChoice.class);
    ChatResponseMessage message = mock(ChatResponseMessage.class);

    when(message.getContent()).thenReturn("ignored");
    when(choice.getMessage()).thenReturn(message);
    when(choice.getFinishReason()).thenReturn(CompletionsFinishReason.CONTENT_FILTERED);
    when(completions.getChoices()).thenReturn(List.of(choice));

    when(openAIClient.getChatCompletions(anyString(), any(ChatCompletionsOptions.class))).thenReturn(completions);

    RuntimeException ex = assertThrows(RuntimeException.class,
      () -> openAiApi.chatWithRetry("sys", "prompt", 1, null, null, null, null, null, parser));

    assertTrue(ex.getMessage().contains("AI extraction failed"));
    assertTrue(ex.getCause() instanceof ContentFilterException);
    verify(openAiRateLimiter).releaseSlot();
  }

  @Test
  @DisplayName("chatWithRetry returns truncated result without parser call")
  void chatWithRetry_whenLengthFinishReason_returnsNullParsedResult() throws InterruptedException {
    when(configuration.getChatModel()).thenReturn("chat-model");
    doNothing().when(openAiRateLimiter).acquireSlot();

    ChatResponseParser<String> parser = mockParser();

    ChatCompletions completions = mock(ChatCompletions.class);
    ChatChoice choice = mock(ChatChoice.class);
    ChatResponseMessage message = mock(ChatResponseMessage.class);
    CompletionsUsage usage = mock(CompletionsUsage.class);

    when(message.getContent()).thenReturn("{\"part\":true}");
    when(choice.getMessage()).thenReturn(message);
    when(choice.getFinishReason()).thenReturn(CompletionsFinishReason.fromString("length"));
    when(completions.getChoices()).thenReturn(List.of(choice));
    when(completions.getUsage()).thenReturn(usage);
    when(usage.getTotalTokens()).thenReturn(99);

    when(openAIClient.getChatCompletions(anyString(), any(ChatCompletionsOptions.class))).thenReturn(completions);

    var result = openAiApi.chatWithRetry("sys", "prompt", 1, null, null, null, null, null, parser);

    assertNull(result.getParsedResult());
    assertEquals(99, result.getTotalTokens());
    assertTrue(result.isTruncated());
    verify(parser, never()).parse(anyString());
  }

  @Test
  @DisplayName("chatWithRetry wraps timeout with OpenAiTimeoutException")
  void chatWithRetry_whenTimeout_throwsOpenAiTimeoutException() throws InterruptedException {
    when(configuration.getChatModel()).thenReturn("chat-model");
    when(configuration.getResponseTimeoutSeconds()).thenReturn(180);
    doNothing().when(openAiRateLimiter).acquireSlot();

    ChatResponseParser<String> parser = mockParser();

    when(openAIClient.getChatCompletions(anyString(), any(ChatCompletionsOptions.class)))
      .thenThrow(new RuntimeException("outer", new TimeoutException("timed out")));

    OpenAiTimeoutException ex = assertThrows(OpenAiTimeoutException.class,
      () -> openAiApi.chatWithRetry("sys", "prompt", 1, null, null, null, null, null, parser));

    assertEquals(180L, ex.getTimeoutSeconds());
    verify(circuitBreaker).recordFailure();
    verify(openAiRateLimiter).releaseSlot();
  }

  @Test
  @DisplayName("chatWithRetry turns content-filter http error into ContentFilterException")
  void chatWithRetry_whenHttpContentFilterError_throwsContentFilterException() throws InterruptedException {
    when(configuration.getChatModel()).thenReturn("chat-model");
    doNothing().when(openAiRateLimiter).acquireSlot();

    HttpResponseException responseException = mock(HttpResponseException.class);
    HttpResponse response = mock(HttpResponse.class);
    when(responseException.getResponse()).thenReturn(response);
    when(response.getStatusCode()).thenReturn(400);
    when(responseException.getMessage()).thenReturn("Bad request {\"error\":\"content_filter\"}");

    when(openAIClient.getChatCompletions(anyString(), any(ChatCompletionsOptions.class))).thenThrow(responseException);

    ContentFilterException ex = assertThrows(ContentFilterException.class,
      () -> openAiApi.chatWithRetry("sys", "prompt", 1, null, null, null, null, null, raw -> raw));

    assertTrue(ex.getMessage().contains("content_filter"));
  }

  @Test
  @DisplayName("deleteIndex returns true when index exists and deletion succeeds")
  void deleteIndex_whenExists_returnsTrue() {
    when(searchIndexClient.getIndex("demo")).thenReturn(mock(SearchIndex.class));

    boolean deleted = openAiApi.deleteIndex("demo");

    assertTrue(deleted);
    verify(searchIndexClient).deleteIndex("demo");
  }

  @Test
  @DisplayName("deleteIndex returns false when index not found")
  void deleteIndex_whenNotFound_returnsFalse() {
    when(searchIndexClient.getIndex("missing")).thenReturn(null);

    boolean deleted = openAiApi.deleteIndex("missing");

    assertFalse(deleted);
    verify(searchIndexClient, never()).deleteIndex(anyString());
  }

  @Test
  @DisplayName("validateIndexExists handles found, missing, and generic errors")
  void validateIndexExists_coversOutcomes() {
    when(searchIndexClient.getIndex("exists")).thenReturn(mock(SearchIndex.class));
    when(searchIndexClient.getIndex("missing")).thenThrow(mock(ResourceNotFoundException.class));
    when(searchIndexClient.getIndex("broken")).thenThrow(new IllegalStateException("boom"));

    assertTrue(openAiApi.validateIndexExists("exists"));
    assertFalse(openAiApi.validateIndexExists("missing"));
    assertThrows(RuntimeException.class, () -> openAiApi.validateIndexExists("broken"));
  }

  @Test
  @DisplayName("buildIndex creates index with vector and semantic settings")
  void buildIndex_withConfiguration_returnsTrue() {
    AiSearchField id = new AiSearchField("id", "Edm.String", true, true, true, false, false, false, null, null, null);
    AiSearchField embedding = new AiSearchField("embedding", "Collection(Edm.Single)", false, true, false, false, true, false, 1536, "profile1", null);

    VectorSearchConfig vectorConfig = new VectorSearchConfig("profile1", "hnsw-config",
      Map.of("m", 4, "efConstruction", 200, "efSearch", 100, "metric", "cosine"), 1536);
    SemanticSearchConfig semantic = new SemanticSearchConfig("sem-config", "id", List.of("entityName"), List.of("entityType"));

    AiSearchIndex request = new AiSearchIndex("my-index", List.of(id, embedding), vectorConfig, semantic);

    assertTrue(openAiApi.buildIndex(request));
    verify(searchIndexClient).createOrUpdateIndex(any(SearchIndex.class));
  }

  @Test
  @DisplayName("uploadDocuments skips empty payload and succeeds with all-success response")
  void uploadDocuments_whenEmptyOrSuccess_behavesAsExpected() throws InterruptedException {
    openAiApi.uploadDocuments("index", List.of());
    verifyNoInteractions(searchClient);

    doNothing().when(openAiRateLimiter).acquireSlot();

    IndexingResult indexingResult = mock(IndexingResult.class);
    when(indexingResult.isSucceeded()).thenReturn(true);

    IndexDocumentsResult uploadResult = mock(IndexDocumentsResult.class);
    when(uploadResult.getResults()).thenReturn(List.of(indexingResult));
    when(searchClient.uploadDocuments(anyList())).thenReturn(uploadResult);

    openAiApi.uploadDocuments("index", List.of(AiSearchSqlIndexDocument.builder().id("1").build()));

    verify(circuitBreaker).checkState();
    verify(circuitBreaker).recordSuccess();
    verify(openAiRateLimiter).releaseSlot();
  }

  @Test
  @DisplayName("uploadDocuments throws when at least one upload result failed")
  void uploadDocuments_whenAnyFailure_throwsRuntimeException() throws InterruptedException {
    doNothing().when(openAiRateLimiter).acquireSlot();

    IndexingResult failed = mock(IndexingResult.class);
    when(failed.isSucceeded()).thenReturn(false);
    when(failed.getKey()).thenReturn("1");

    IndexDocumentsResult uploadResult = mock(IndexDocumentsResult.class);
    when(uploadResult.getResults()).thenReturn(List.of(failed));
    when(searchClient.uploadDocuments(anyList())).thenReturn(uploadResult);

    RuntimeException ex = assertThrows(RuntimeException.class,
      () -> openAiApi.uploadDocuments("index", List.of(AiSearchSqlIndexDocument.builder().id("1").build())));

    assertTrue(ex.getMessage().contains("Failed to upload documents"));
    verify(circuitBreaker, atLeastOnce()).recordFailure();
  }
}

