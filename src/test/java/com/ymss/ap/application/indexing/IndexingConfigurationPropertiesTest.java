package com.ymss.ap.application.indexing;

import com.ymss.ap.application.indexing.configuration.GitHubPathProperties;
import com.ymss.ap.application.indexing.configuration.IndexUploadProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Indexing Configuration Properties - Unit Tests")
class IndexingConfigurationPropertiesTest {

  @Test
  @DisplayName("IndexUploadProperties exposes expected defaults")
  void indexUploadProperties_defaultsAreSet() {
    IndexUploadProperties properties = new IndexUploadProperties();

    assertEquals(100, properties.getBatchSize());
    assertEquals(1000, properties.getUploadBatchSize());
    assertEquals(10, properties.getMaxConcurrentEmbeddingThreads());
    assertEquals(300, properties.getEmbeddingTimeoutSeconds());
  }

  @Test
  @DisplayName("GitHubPathProperties stores configured root path")
  void gitHubPathProperties_storesRootPath() {
    GitHubPathProperties properties = new GitHubPathProperties();
    properties.setRootPath("/repo/root");

    assertEquals("/repo/root", properties.getRootPath());
  }
}

