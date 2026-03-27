package com.ymss.ap.external.api.azure.openai.configuration;

import com.azure.ai.openai.OpenAIClient;
import com.azure.ai.openai.OpenAIClientBuilder;
import com.azure.ai.openai.OpenAIServiceVersion;
import com.azure.core.http.HttpClient;
import com.azure.identity.ClientSecretCredential;
import com.ymss.ap.external.api.azure.configuration.AzureOAuthConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.ai.azure.openai.AzureOpenAiEmbeddingModel;
import org.springframework.ai.embedding.EmbeddingModel;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("OpenAiClientConfiguration - Unit Tests")
class OpenAiClientConfigurationTest {

  private OpenAiClientConfiguration config;

  @BeforeEach
  void setUp() {
    AzureOAuthConfiguration auth = new AzureOAuthConfiguration();
    auth.setTenantId("tenant");
    auth.setClientId("client");
    auth.setClientSecret("secret");

    OpenAiConfiguration openAiConfiguration = new OpenAiConfiguration();
    openAiConfiguration.setSearchUrl("https://search.local");
    openAiConfiguration.setOpenAiUrl("https://openai.local");
    openAiConfiguration.setEmbeddingModel("text-embedding");

    config = new OpenAiClientConfiguration(auth, openAiConfiguration);
  }

  @Test
  @DisplayName("clientSecretCredential bean is created")
  void clientSecretCredential_isCreated() {
    ClientSecretCredential credential = config.clientSecretCredential();
    assertNotNull(credential);
  }

  @Test
  @DisplayName("httpClient bean is created")
  void httpClient_isCreated() {
    HttpClient httpClient = config.httpClient();
    assertNotNull(httpClient);
  }

  @Test
  @DisplayName("search client builders are created")
  void searchClientBuilders_areCreated() {
    ClientSecretCredential credential = config.clientSecretCredential();

    assertNotNull(config.searchClientBuilder(credential));
    assertNotNull(config.searchIndexClient(credential));
    assertNotNull(config.searchClient(credential));
  }

  @Test
  @DisplayName("openAiClient delegates to builder with expected service version")
  void openAiClient_usesBuilder() {
    OpenAIClientBuilder builder = Mockito.mock(OpenAIClientBuilder.class);
    OpenAIClient client = Mockito.mock(OpenAIClient.class);

    when(builder.serviceVersion(OpenAIServiceVersion.V2025_01_01_PREVIEW)).thenReturn(builder);
    when(builder.buildClient()).thenReturn(client);

    OpenAIClient result = config.openAiClient(builder);

    assertSame(client, result);
    verify(builder).serviceVersion(OpenAIServiceVersion.V2025_01_01_PREVIEW);
    verify(builder).buildClient();
  }

  @Test
  @DisplayName("openAiClientBuilder and embeddingModel beans are created")
  void openAiClientBuilder_andEmbeddingModel_areCreated() {
    ClientSecretCredential credential = config.clientSecretCredential();
    HttpClient httpClient = config.httpClient();

    OpenAIClientBuilder builder = config.openAiClientBuilder(credential, httpClient);
    assertNotNull(builder);

    OpenAIClient openAIClient = Mockito.mock(OpenAIClient.class);
    EmbeddingModel model = config.embeddingModel(openAIClient);

    assertNotNull(model);
    assertSame(AzureOpenAiEmbeddingModel.class, model.getClass());
    verify(openAIClient, Mockito.never()).getChatCompletions(any(), any());
  }
}

