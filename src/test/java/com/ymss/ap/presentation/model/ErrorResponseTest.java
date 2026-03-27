package com.ymss.ap.presentation.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ErrorResponse - Unit Tests")
class ErrorResponseTest {

  @Test
  @DisplayName("all args constructor stores all values")
  void allArgsConstructor_storesValues() {
    LocalDateTime timestamp = LocalDateTime.of(2026, 3, 27, 12, 0, 0);

    ErrorResponse response = new ErrorResponse("Bad Request", "Invalid payload", "/v1/index/create", 400, timestamp);

    assertEquals("Bad Request", response.getError());
    assertEquals("Invalid payload", response.getMessage());
    assertEquals("/v1/index/create", response.getPath());
    assertEquals(400, response.getStatus());
    assertEquals(timestamp, response.getTimestamp());
  }

  @Test
  @DisplayName("short constructor stores fields and initializes timestamp")
  void shortConstructor_initializesTimestamp() {
    LocalDateTime before = LocalDateTime.now().minusSeconds(1);

    ErrorResponse response = new ErrorResponse("Internal Server Error", "Unexpected failure", 500);

    LocalDateTime after = LocalDateTime.now().plusSeconds(1);
    assertEquals("Internal Server Error", response.getError());
    assertEquals("Unexpected failure", response.getMessage());
    assertEquals(500, response.getStatus());
    assertNotNull(response.getTimestamp());
    assertFalse(response.getTimestamp().isBefore(before));
    assertFalse(response.getTimestamp().isAfter(after));
  }

  @Test
  @DisplayName("lombok generated equality and hashcode are based on field values")
  void equalsAndHashCode_useFieldValues() {
    LocalDateTime timestamp = LocalDateTime.of(2026, 3, 27, 8, 30, 0);

    ErrorResponse left = new ErrorResponse("Not Found", "Missing", "/v1/files/1", 404, timestamp);
    ErrorResponse right = new ErrorResponse("Not Found", "Missing", "/v1/files/1", 404, timestamp);

    assertEquals(left, right);
    assertEquals(left.hashCode(), right.hashCode());
  }
}

