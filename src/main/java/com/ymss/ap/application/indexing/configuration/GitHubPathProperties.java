package com.ymss.ap.application.indexing.configuration;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

/**
 * Configuration properties for GitHub path transformation.
 * Used to convert absolute local file paths to GitHub URLs for index documents.
 */
@Data
@Validated
@Configuration
@ConfigurationProperties(prefix = "github.path")
public class GitHubPathProperties {

  /**
   * Root path to be removed from absolute file paths when transforming to GitHub URLs.
   * Example: /Users/shashya/IdeaProjects/ai-index-service/../improvised/
   */
  @NotBlank(message = "GitHub root path must be configured")
  private String rootPath;
}
