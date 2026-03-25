package com.ymss.ap.external.api.azure.openai.configuration;

import com.azure.ai.openai.OpenAIClient;
import com.azure.ai.openai.OpenAIClientBuilder;
import com.azure.ai.openai.OpenAIServiceVersion;
import com.azure.core.http.HttpClient;
import com.azure.core.http.netty.NettyAsyncHttpClientBuilder;
import com.azure.identity.ClientSecretCredential;
import com.azure.identity.ClientSecretCredentialBuilder;
import com.azure.search.documents.SearchClient;
import com.azure.search.documents.SearchClientBuilder;
import com.azure.search.documents.indexes.SearchIndexClient;
import com.azure.search.documents.indexes.SearchIndexClientBuilder;
import com.ymss.ap.external.api.azure.configuration.AzureOAuthConfiguration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.azure.openai.AzureOpenAiEmbeddingModel;
import org.springframework.ai.azure.openai.AzureOpenAiEmbeddingOptions;
import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.time.Duration;

@Profile("!test")
@Configuration
@RequiredArgsConstructor
@Slf4j
public class OpenAiClientConfiguration {

  private final AzureOAuthConfiguration authConfiguration;
  private final OpenAiConfiguration openAiConfiguration;

  @Bean
  public ClientSecretCredential clientSecretCredential() {
    return new ClientSecretCredentialBuilder()
      .tenantId(authConfiguration.getTenantId())
      .clientId(authConfiguration.getClientId())
      .clientSecret(authConfiguration.getClientSecret())
      .build();
  }

  @Bean
  public HttpClient httpClient() {
    return new NettyAsyncHttpClientBuilder()
      .connectTimeout(Duration.ofSeconds(openAiConfiguration.getConnectionTimeoutSeconds()))
      .responseTimeout(Duration.ofSeconds(openAiConfiguration.getResponseTimeoutSeconds()))
      .build();
  }

  @Bean
  public SearchClientBuilder searchClientBuilder(ClientSecretCredential clientSecretCredential) {
    return new SearchClientBuilder()
      .endpoint(openAiConfiguration.getSearchUrl())
      .credential(clientSecretCredential);
  }

  @Bean
  public SearchIndexClient searchIndexClient(ClientSecretCredential credential) {
    return new SearchIndexClientBuilder()
      .endpoint(openAiConfiguration.getSearchUrl())
      .credential(credential)
      .buildClient();
  }


  @Bean
  public SearchClient searchClient(ClientSecretCredential credential) {
    log.info("Creating SearchClient with endpoint: {} and index: {}", openAiConfiguration.getSearchUrl(), "sg-cas-index");
    return new SearchClientBuilder()
      .endpoint(openAiConfiguration.getSearchUrl())
      .credential(credential)
      .indexName("my-ai-index")
      .buildClient();
  }

  @Bean
  public OpenAIClientBuilder openAiClientBuilder(ClientSecretCredential clientSecretCredential, HttpClient httpClient) {
    return new OpenAIClientBuilder()
      .endpoint(openAiConfiguration.getOpenAiUrl())
      .credential(clientSecretCredential)
      .httpClient(httpClient);
  }

  @Bean
  public OpenAIClient openAiClient(OpenAIClientBuilder openAiClientBuilder) {
    return openAiClientBuilder
      .serviceVersion(OpenAIServiceVersion.V2025_01_01_PREVIEW)
      .buildClient();
  }

  @Bean
  public EmbeddingModel embeddingModel(OpenAIClient openAiClient) {
    return new AzureOpenAiEmbeddingModel(openAiClient, MetadataMode.EMBED, AzureOpenAiEmbeddingOptions.builder()
      .deploymentName(openAiConfiguration.getEmbeddingModel())
      .build());
  }
}
