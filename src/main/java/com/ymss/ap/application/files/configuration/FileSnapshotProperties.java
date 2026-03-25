package com.ymss.ap.application.files.configuration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Data
@Validated
@Configuration
@ConfigurationProperties(prefix = "file-snapshot")
public class FileSnapshotProperties {
  private boolean enabled;
  private List<String> locations;
  private List<String> extensions;
}

