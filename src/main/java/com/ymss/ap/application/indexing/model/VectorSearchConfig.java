package com.ymss.ap.application.indexing.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class VectorSearchConfig {
  private String profileName;
  private String algorithmName;
  private Map<String, Object> algorithmParameters;
  private Integer dimensions;
}
