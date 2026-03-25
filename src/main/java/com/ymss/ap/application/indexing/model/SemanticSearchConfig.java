package com.ymss.ap.application.indexing.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SemanticSearchConfig {
  private String configName;
  private String titleField;
  private List<String> contentFields;
  private List<String> keywordsFields;
}
