package com.ymss.ap.presentation.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Standard error response model for API errors.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ErrorResponse {

  private String error;
  private String message;
  private String path;
  private int status;
  private LocalDateTime timestamp;

  public ErrorResponse(String error, String message, int status) {
    this.error = error;
    this.message = message;
    this.status = status;
    this.timestamp = LocalDateTime.now();
  }
}
