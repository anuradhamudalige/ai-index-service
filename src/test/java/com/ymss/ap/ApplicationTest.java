package com.ymss.ap;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@DisplayName("Application - Unit Test")
public class ApplicationTest {

  @InjectMocks
  Application application;

  @Test
  @DisplayName("Should create application instance successfully")
  public void testRunApplication() {
    Assertions.assertNotNull(application);
  }
}