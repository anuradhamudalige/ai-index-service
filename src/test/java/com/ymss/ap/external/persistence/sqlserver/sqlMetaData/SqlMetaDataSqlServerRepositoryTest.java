package com.ymss.ap.external.persistence.sqlserver.sqlMetaData;

import com.ymss.ap.application.files.model.ProcessingStatus;
import com.ymss.ap.application.files.model.ReferencedObject;
import com.ymss.ap.application.files.model.SqlMetaData;
import com.ymss.ap.external.persistence.sqlserver.sqlMetaData.entity.SqlMetadataEntity;
import com.ymss.ap.external.persistence.sqlserver.sqlMetaData.repository.SqlMetadataJdbcRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("SqlMetaDataSqlServerRepository - Unit Tests")
class SqlMetaDataSqlServerRepositoryTest {

  @Mock
  private SqlMetadataJdbcRepository jdbcRepository;

  @Test
  @DisplayName("saveAll maps domain models to entities")
  void saveAll_mapsAndDelegates() {
    SqlMetaData model = SqlMetaData.builder()
      .fileMetadataId(1L)
      .entityName("orders")
      .status(ProcessingStatus.QUEUED)
      .referencedObjects(List.of(ReferencedObject.builder().name("dbo.orders").type("TABLE").build()))
      .build();

    SqlMetaDataSqlServerRepository repository = new SqlMetaDataSqlServerRepository(jdbcRepository);
    repository.saveAll(List.of(model));

    verify(jdbcRepository).saveAll(anyList());
  }

  @Test
  @DisplayName("findByFileMetadataId filters and maps entities")
  void findByFileMetadataId_filtersAndMaps() {
    SqlMetadataEntity first = SqlMetadataEntity.builder().fileMetadataId(10L).entityName("A").status("QUEUED").build();
    SqlMetadataEntity second = SqlMetadataEntity.builder().fileMetadataId(11L).entityName("B").status("QUEUED").build();
    when(jdbcRepository.findAll()).thenReturn(List.of(first, second));

    SqlMetaDataSqlServerRepository repository = new SqlMetaDataSqlServerRepository(jdbcRepository);

    List<SqlMetaData> result = repository.findByFileMetadataId(11L);

    assertEquals(1, result.size());
    assertEquals("B", result.getFirst().getEntityName());
  }

  @Test
  @DisplayName("findByStatus maps paged entities")
  void findByStatus_mapsPage() {
    SqlMetadataEntity entity = SqlMetadataEntity.builder().fileMetadataId(10L).entityName("A").status("QUEUED").build();
    when(jdbcRepository.findByStatus("QUEUED", PageRequest.of(0, 1)))
      .thenReturn(new PageImpl<>(List.of(entity), PageRequest.of(0, 1), 1));

    SqlMetaDataSqlServerRepository repository = new SqlMetaDataSqlServerRepository(jdbcRepository);

    var page = repository.findByStatus(ProcessingStatus.QUEUED, PageRequest.of(0, 1));

    assertEquals(1, page.getTotalElements());
    assertEquals("A", page.getContent().getFirst().getEntityName());
  }

  @Test
  @DisplayName("updateStatus delegates enum name and error message")
  void updateStatus_delegates() {
    SqlMetaDataSqlServerRepository repository = new SqlMetaDataSqlServerRepository(jdbcRepository);

    repository.updateStatus(99L, ProcessingStatus.ERROR, "boom");

    verify(jdbcRepository).updateStatus(99L, "ERROR", "boom");
  }
}

