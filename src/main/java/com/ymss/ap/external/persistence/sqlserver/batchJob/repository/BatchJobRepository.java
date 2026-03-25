package com.ymss.ap.external.persistence.sqlserver.batchJob.repository;

import com.ymss.ap.external.persistence.sqlserver.batchJob.entity.BatchJobEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for managing batch job entities.
 */
@Repository
public interface BatchJobRepository extends JpaRepository<BatchJobEntity, Long> {

  /**
   * Find a batch job by its unique job ID.
   *
   * @param jobId the job ID
   * @return the batch job, or empty if not found
   */
  Optional<BatchJobEntity> findByJobId(String jobId);
}
