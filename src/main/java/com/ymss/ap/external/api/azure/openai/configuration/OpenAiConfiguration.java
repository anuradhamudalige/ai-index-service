package com.ymss.ap.external.api.azure.openai.configuration;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "azure.openai")
@Getter
@Setter
public class OpenAiConfiguration {
  private String searchUrl;
  private String openAiUrl;
  private String embeddingModel;
  private String chatModel;
  private String embeddingsApiVersion;
  private Integer topK;
  private Integer maxTokens;
  private Integer nearestNeighborCount;
  private String semanticConfigurationName;
  private String primaryDocumentIndexName;
  private String secondaryDocumentIndexName;
  private String documentLogicalIndex;
  private String scoringProfile;
  private Integer connectionTimeoutSeconds = 60; // Default 3 minutes
  private Integer responseTimeoutSeconds = 180; // Default 3 minutes
}
