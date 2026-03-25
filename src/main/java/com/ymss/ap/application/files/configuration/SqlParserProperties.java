package com.ymss.ap.application.files.configuration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

@Data
@Validated
@Configuration
@ConfigurationProperties(prefix = "sql.parser")
public class SqlParserProperties {
  /**
   * Number of files to process in a batch.
   */
  private int batchSize = 50;

  /**
   * File size threshold (in bytes) to switch to streaming mode for large files.
   */
  private long largeFileThresholdBytes = 5242880; // 5MB

  /**
   * Maximum number of concurrent threads for processing files.
   */
  private int maxConcurrentThreads = 20;

  /**
   * Delay in milliseconds between processing each file to avoid rate limiting.
   */
  private long delayBetweenFilesMs = 100;

  /**
   * Maximum number of retry attempts for failed files.
   */
  private int maxRetries = 3;

  /**
   * Maximum number of concurrent OpenAI API calls across all threads.
   */
  private int maxConcurrentOpenaiCalls = 8;

  /**
   * Maximum wait time in seconds for acquiring an OpenAI API slot.
   */
  private long openaiSemaphoreWaitTimeoutSeconds = 300;

  /**
   * Maximum number of concurrent detail extraction calls during chunked parsing.
   * Controls parallelism when extracting columns, referencedColumns, sqlText, and referencedObjects.
   */
  private int chunkedMaxParallelDetailCalls = 40;

  /**
   * Whether to retry individual detail extraction calls if they fail during chunked parsing.
   */
  private boolean chunkedRetryOnFailure = true;
}

