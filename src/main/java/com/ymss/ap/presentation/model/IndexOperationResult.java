package com.ymss.ap.presentation.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO for index operations (delete/build).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class IndexOperationResult {
  @Schema(description = "Operation status: SUCCESS, NOT_FOUND, ERROR")
  private String status;

  @Schema(description = "Human-readable message")
  private String message;
}

