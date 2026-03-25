package com.ymss.ap.application.indexing.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Represents a field definition for Azure Cognitive Search index.
 * Supports both primitive and complex data types through flattening or JSON serialization.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiSearchField {
  private String name;
  private String type;
  private Boolean key;
  private Boolean searchable;
  private Boolean filterable;
  private Boolean facetable;
  private Boolean collection;
  private Boolean complexType;
  private Integer vectorDimensions;
  private String vectorProfile;

  /**
   * For complex types: list of sub-fields extracted from the complex type.
   * These represent flattened properties of a nested object.
   */
  private List<AiSearchField> subFields;
}
