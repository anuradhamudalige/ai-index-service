package com.ymss.ap.application.files.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("FileProcessingResult - Unit Tests")
class FileProcessingResultTest {

  @Test
  @DisplayName("success factory sets success fields")
  void success_factoryBuildsExpectedResult() {
    FileProcessingResult result = FileProcessingResult.success(7L, 3);

    assertEquals(7L, result.getFileId());
    assertTrue(result.isSuccess());
    assertEquals(3, result.getMetadataCount());
    assertNull(result.getErrorMessage());
  }

  @Test
  @DisplayName("failure factory sets failure fields")
  void failure_factoryBuildsExpectedResult() {
    FileProcessingResult result = FileProcessingResult.failure(9L, "bad sql");

    assertEquals(9L, result.getFileId());
    assertFalse(result.isSuccess());
    assertEquals(0, result.getMetadataCount());
    assertEquals("bad sql", result.getErrorMessage());
  }
}

