package com.ymss.ap.application.files.service;

import lombok.Builder;
import lombok.Getter;

/**
 * Result of processing a single file.
 * Encapsulates success/failure status and associated metadata.
 */
@Getter
@Builder
public class FileProcessingResult {
  private final Long fileId;
  private final boolean success;
  private final String errorMessage;
  private final int metadataCount;

  public static FileProcessingResult success(Long fileId, int metadataCount) {
    return FileProcessingResult.builder()
      .fileId(fileId)
      .success(true)
      .metadataCount(metadataCount)
      .build();
  }

  public static FileProcessingResult failure(Long fileId, String errorMessage) {
    return FileProcessingResult.builder()
      .fileId(fileId)
      .success(false)
      .errorMessage(errorMessage)
      .metadataCount(0)
      .build();
  }
}
