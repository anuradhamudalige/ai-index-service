package com.ymss.ap.application.indexing.configuration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for Azure AI Search index upload operations.
 */
@Data
@Validated
@Configuration
@ConfigurationProperties(prefix = "index.upload")
public class IndexUploadProperties {
  /**
   * Number of sql_metadata records to fetch per database query page.
   */
  private int batchSize = 100;

  /**
   * Maximum number of documents to upload to Azure AI Search in a single batch.
   * Azure AI Search supports up to 1000 documents per batch.
   */
  private int uploadBatchSize = 1000;

  /**
   * Maximum number of concurrent threads for generating embeddings.
   */
  private int maxConcurrentEmbeddingThreads = 10;

  /**
   * Timeout in seconds for embedding generation tasks.
   */
  private long embeddingTimeoutSeconds = 300;
}
