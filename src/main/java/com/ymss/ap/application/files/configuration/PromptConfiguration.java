package com.ymss.ap.application.files.configuration;

import com.ymss.ap.application.core.model.ChatPromptDuet;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "prompt")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PromptConfiguration {
  private ChatPromptDuet businessDescription;
  private ChatPromptDuet databaseAnalysis;

  // Chunked parsing prompts (used when token limit is exceeded)
  private ChatPromptDuet chunkedLightweightAnalysis;
  private ChatPromptDuet chunkedColumnsAnalysis;
  private ChatPromptDuet chunkedReferencedColumnsAnalysis;
  private ChatPromptDuet chunkedSqlTextAnalysis;
  private ChatPromptDuet chunkedReferencedObjectsAnalysis;
}
