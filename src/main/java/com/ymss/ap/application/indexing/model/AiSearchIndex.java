package com.ymss.ap.application.indexing.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiSearchIndex {
  @Schema(description = "Name of the index to create")
  private String indexName;

  @Schema(description = "List of fields for the index")
  private List<AiSearchField> fields;

  @Schema(description = "Vector search configuration (optional)")
  private VectorSearchConfig vectorSearch;

  @Schema(description = "Semantic search configuration (optional)")
  private SemanticSearchConfig semanticSearch;
}

