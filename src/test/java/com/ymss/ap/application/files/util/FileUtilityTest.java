package com.ymss.ap.application.files.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for FileUtility class.
 */
@DisplayName("FileUtility - Unit Tests")
class FileUtilityTest {

  @Test
  @DisplayName("Should clean whitespace including tabs from SQL file")
  void testReadFileCleanWhitespace_WithTabsInSqlFile() throws Exception {
    // Given
    Path testFilePath = Paths.get("src/test/resources/data/test-scripts-with-tab.sql");
    assertTrue(Files.exists(testFilePath), "Test file should exist");

    Long fileSize = Files.size(testFilePath);

    // When
    String result = FileUtility.readFileCleanWhitespace(testFilePath, fileSize);

    // Then
    assertNotNull(result, "Result should not be null");
    assertFalse(result.isEmpty(), "Result should not be empty");

    // Verify no tabs remain in the result
    assertFalse(result.contains("\t"), "Result should not contain tab characters");

    // Verify no multiple consecutive spaces
    assertFalse(result.contains("  "), "Result should not contain multiple consecutive spaces");

    // Verify content is preserved (check for known content from the SQL file)
    assertTrue(result.contains("S101170_EXP_RATES_CG_20190405.sql"),
        "Should contain script name");
    assertTrue(result.contains("Rohit Sharma"),
        "Should contain author name");
    assertTrue(result.contains("pkg_imp_exp_data_sg.export_data"),
        "Should contain function call");
    assertTrue(result.contains("TCOVERAGE_PREMIUMS"),
        "Should contain table name");
    assertTrue(result.contains("TCOMMISSION_RATES"),
        "Should contain table name");

    // Verify empty lines are removed
    assertFalse(result.contains("\n\n"), "Result should not contain empty lines");

    // Print result for manual verification
    System.out.println("Cleaned content length: " + result.length());
    System.out.println("First 200 chars: " + result.substring(0, Math.min(200, result.length())));
  }

  @Test
  @DisplayName("Should handle file with multiple tabs between words")
  void testReadFileCleanWhitespace_WithMultipleTabs() throws Exception {
    // Given - Create a temporary file with multiple tabs
    Path tempFile = Files.createTempFile("test-tabs-", ".txt");
    String content = "Hello\t\t\t\t\tWorld\n" +
                     "This\t\tis\t\t\ta\t\t\t\t\t\ttest\n" +
                     "\t\t\tIndented\t\t\tline\n" +
                     "Normal line";
    Files.writeString(tempFile, content);

    try {
      Long fileSize = Files.size(tempFile);

      // When
      String result = FileUtility.readFileCleanWhitespace(tempFile, fileSize);

      // Then
      assertEquals("Hello World This is a test Indented line Normal line", result);
      assertFalse(result.contains("\t"), "Should not contain tabs");
      assertFalse(result.contains("  "), "Should not contain multiple spaces");
    } finally {
      Files.deleteIfExists(tempFile);
    }
  }

  @Test
  @DisplayName("Should handle file with mixed whitespace (spaces and tabs)")
  void testReadFileCleanWhitespace_WithMixedWhitespace() throws Exception {
    // Given
    Path tempFile = Files.createTempFile("test-mixed-", ".txt");
    String content = "   \t\t  Spaces  \t\tand   \t  tabs   \t\t  \n" +
                     "Multiple    spaces\t\ttabs\t\t\there";
    Files.writeString(tempFile, content);

    try {
      Long fileSize = Files.size(tempFile);

      // When
      String result = FileUtility.readFileCleanWhitespace(tempFile, fileSize);

      // Then
      assertEquals("Spaces and tabs Multiple spaces tabs here", result);
      assertFalse(result.contains("\t"), "Should not contain tabs");
      assertFalse(result.contains("  "), "Should not contain multiple spaces");
    } finally {
      Files.deleteIfExists(tempFile);
    }
  }

  @Test
  @DisplayName("Should remove empty lines")
  void testReadFileCleanWhitespace_RemovesEmptyLines() throws Exception {
    // Given
    Path tempFile = Files.createTempFile("test-empty-lines-", ".txt");
    String content = "Line 1\n" +
                     "\n" +
                     "Line 2\n" +
                     "   \n" +
                     "\t\t\n" +
                     "Line 3";
    Files.writeString(tempFile, content);

    try {
      Long fileSize = Files.size(tempFile);

      // When
      String result = FileUtility.readFileCleanWhitespace(tempFile, fileSize);

      // Then
      assertEquals("Line 1 Line 2 Line 3", result);
      assertFalse(result.contains("\n"), "Should not contain newlines");
    } finally {
      Files.deleteIfExists(tempFile);
    }
  }

  @Test
  @DisplayName("Should handle empty file")
  void testReadFileCleanWhitespace_EmptyFile() throws Exception {
    // Given
    Path tempFile = Files.createTempFile("test-empty-", ".txt");
    Files.writeString(tempFile, "");

    try {
      Long fileSize = Files.size(tempFile);

      // When
      String result = FileUtility.readFileCleanWhitespace(tempFile, fileSize);

      // Then
      assertEquals("", result);
    } finally {
      Files.deleteIfExists(tempFile);
    }
  }

  @Test
  @DisplayName("Should handle file with only whitespace")
  void testReadFileCleanWhitespace_OnlyWhitespace() throws Exception {
    // Given
    Path tempFile = Files.createTempFile("test-whitespace-", ".txt");
    String content = "   \n" +
                     "\t\t\t\n" +
                     "  \t  \t  \n";
    Files.writeString(tempFile, content);

    try {
      Long fileSize = Files.size(tempFile);

      // When
      String result = FileUtility.readFileCleanWhitespace(tempFile, fileSize);

      // Then
      assertEquals("", result);
    } finally {
      Files.deleteIfExists(tempFile);
    }
  }

  @Test
  @DisplayName("Should get correct file extension")
  void testGetExtension() {
    assertEquals("txt", FileUtility.getExtension("file.txt"));
    assertEquals("sql", FileUtility.getExtension("script.sql"));
    assertEquals("java", FileUtility.getExtension("Test.java"));
    assertEquals("", FileUtility.getExtension("noextension"));
    assertEquals("", FileUtility.getExtension(""));
    assertEquals("gz", FileUtility.getExtension("archive.tar.gz"));
  }

  @Test
  @DisplayName("Should compute checksum for file")
  void testComputeChecksum() throws Exception {
    // Given
    Path tempFile = Files.createTempFile("test-checksum-", ".txt");
    Files.writeString(tempFile, "Test content for checksum");

    try {
      // When
      String checksum = FileUtility.computeChecksum(tempFile);

      // Then
      assertNotNull(checksum);
      assertFalse(checksum.isEmpty());
      assertEquals(64, checksum.length()); // SHA-256 produces 64 hex characters

      // Verify same content produces same checksum
      String checksum2 = FileUtility.computeChecksum(tempFile);
      assertEquals(checksum, checksum2);
    } finally {
      Files.deleteIfExists(tempFile);
    }
  }
}

