package com.ymss.ap.external.persistence.sqlserver.fileMetaData;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("FileMetaDataBatchRepositoryImpl - Unit Tests")
class FileMetaDataBatchRepositoryImplTest {

  @Mock
  private JdbcTemplate jdbcTemplate;

  @Test
  @DisplayName("batchUpdateStatus returns 0 for null or empty ids")
  void batchUpdateStatus_withEmptyInput_returnsZero() {
    FileMetaDataBatchRepositoryImpl repository = new FileMetaDataBatchRepositoryImpl(jdbcTemplate);

    assertEquals(0, repository.batchUpdateStatus(null, "QUEUED"));
    assertEquals(0, repository.batchUpdateStatus(List.of(), "QUEUED"));
    verifyNoInteractions(jdbcTemplate);
  }

  @Test
  @DisplayName("batchUpdateStatus sums batch results")
  void batchUpdateStatus_sumsAffectedRows() {
    when(jdbcTemplate.batchUpdate(anyString(), eq(List.of(1L, 2L)), eq(2), any(ParameterizedPreparedStatementSetter.class)))
      .thenReturn(new int[][]{{1, 1}, {1}});

    FileMetaDataBatchRepositoryImpl repository = new FileMetaDataBatchRepositoryImpl(jdbcTemplate);

    int updated = repository.batchUpdateStatus(List.of(1L, 2L), "COMPLETED");

    assertEquals(3, updated);
  }

  @Test
  @DisplayName("batchUpdateStatusAndError returns 0 for null or empty failures")
  void batchUpdateStatusAndError_withEmptyInput_returnsZero() {
    FileMetaDataBatchRepositoryImpl repository = new FileMetaDataBatchRepositoryImpl(jdbcTemplate);

    assertEquals(0, repository.batchUpdateStatusAndError(null));
    assertEquals(0, repository.batchUpdateStatusAndError(Map.of()));
    verifyNoInteractions(jdbcTemplate);
  }

  @SuppressWarnings("unchecked")
  @Test
  @DisplayName("batchUpdateStatusAndError truncates long error message in statement setter")
  void batchUpdateStatusAndError_truncatesErrorMessage() throws SQLException {
    when(jdbcTemplate.batchUpdate(anyString(), any(List.class), eq(1), any(ParameterizedPreparedStatementSetter.class)))
      .thenReturn(new int[][]{{1}});

    FileMetaDataBatchRepositoryImpl repository = new FileMetaDataBatchRepositoryImpl(jdbcTemplate);

    String longMessage = "x".repeat(1500);
    repository.batchUpdateStatusAndError(Map.of(99L, longMessage));

    ArgumentCaptor<ParameterizedPreparedStatementSetter<Map.Entry<Long, String>>> setterCaptor =
      ArgumentCaptor.forClass(ParameterizedPreparedStatementSetter.class);

    verify(jdbcTemplate).batchUpdate(anyString(), any(List.class), eq(1), setterCaptor.capture());

    PreparedStatement ps = mock(PreparedStatement.class);
    setterCaptor.getValue().setValues(ps, Map.entry(99L, longMessage));

    verify(ps).setString(eq(1), argThat(s -> s != null && s.length() == 1000));
    verify(ps).setLong(2, 99L);
  }
}

