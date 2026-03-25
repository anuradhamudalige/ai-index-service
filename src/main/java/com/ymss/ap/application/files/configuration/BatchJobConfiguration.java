package com.ymss.ap.application.files.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Configuration for async batch job processing.
 * Creates a dedicated thread pool for background job execution.
 */
@Configuration
@EnableAsync
public class BatchJobConfiguration {

  /**
   * Create a dedicated executor for batch job processing.
   * Separate from web request threads to prevent OSIV issues.
   *
   * @return the configured executor
   */
  @Bean(name = "batchJobTaskExecutor")
  public Executor batchJobTaskExecutor() {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(2);
    executor.setMaxPoolSize(5);
    executor.setQueueCapacity(100);
    executor.setThreadNamePrefix("batch-job-");
    executor.setWaitForTasksToCompleteOnShutdown(true);
    executor.setAwaitTerminationSeconds(60);
    executor.initialize();
    return executor;
  }
}
