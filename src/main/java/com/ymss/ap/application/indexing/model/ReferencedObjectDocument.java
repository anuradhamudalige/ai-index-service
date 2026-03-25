package com.ymss.ap.application.indexing.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Complex type representing a referenced database object.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferencedObjectDocument {
  /**
   * Type of the referenced object (TABLE, VIEW, PROCEDURE, FUNCTION, etc.).
   */
  @JsonProperty("objectType")
  private String objectType;

  /**
   * Name of the referenced object.
   */
  @JsonProperty("objectName")
  private String objectName;
}
