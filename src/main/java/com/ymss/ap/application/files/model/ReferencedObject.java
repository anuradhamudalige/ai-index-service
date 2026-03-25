package com.ymss.ap.application.files.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Represents a referenced database object (table, view, function, etc.) in a SQL statement.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferencedObject {
  /**
   * The name of the referenced object.
   */
  private String name;
  /**
   * The type of the referenced object (TABLE, VIEW, FUNCTION, PROCEDURE, TRIGGER, etc.).
   */
  private String type;
}

