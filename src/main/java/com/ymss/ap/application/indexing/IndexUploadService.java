package com.ymss.ap.application.indexing;

/**
 * Service interface for uploading SQL metadata documents to Azure AI Search indexes.
 */
public interface IndexUploadService {
  /**
   * Start an asynchronous index upload job for the specified index.
   * Validates that the index exists, creates a batch job, and triggers async processing.
   *
   * @param indexName the name of the Azure AI Search index to upload documents to
   * @return the batch job ID for tracking progress
   * @throws IllegalArgumentException if indexName is invalid
   * @throws RuntimeException         if index validation or job creation fails
   */
  String startIndexUpload(String indexName);

  /**
   * Execute the index upload process for a given job.
   * This method is called asynchronously by the IndexUploadExecutor.
   * Queries sql_metadata records with status QUEUED, generates embeddings,
   * uploads documents to Azure AI Search, and updates status to INDEXED.
   *
   * @param jobId     the batch job ID
   * @param indexName the name of the index to upload to
   */
  void executeIndexUpload(String jobId, String indexName);
}
