package com.ymss.ap.presentation.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("IndexOperationResult - Unit Tests")
class IndexOperationResultTest {

  @Test
  @DisplayName("all args constructor stores status and message")
  void allArgsConstructor_storesValues() {
    IndexOperationResult result = new IndexOperationResult("SUCCESS", "Index created.");

    assertEquals("SUCCESS", result.getStatus());
    assertEquals("Index created.", result.getMessage());
  }

  @Test
  @DisplayName("no args constructor supports mutable setter access")
  void noArgsConstructor_supportsSetters() {
    IndexOperationResult result = new IndexOperationResult();
    result.setStatus("ERROR");
    result.setMessage("Failure");

    assertEquals("ERROR", result.getStatus());
    assertEquals("Failure", result.getMessage());
  }

  @Test
  @DisplayName("lombok generated equality, hashcode and toString include fields")
  void equalsHashCodeAndToString_includeFields() {
    IndexOperationResult left = new IndexOperationResult("NOT_FOUND", "Missing index");
    IndexOperationResult right = new IndexOperationResult("NOT_FOUND", "Missing index");

    assertEquals(left, right);
    assertEquals(left.hashCode(), right.hashCode());
    assertTrue(left.toString().contains("NOT_FOUND"));
    assertTrue(left.toString().contains("Missing index"));
  }
}

