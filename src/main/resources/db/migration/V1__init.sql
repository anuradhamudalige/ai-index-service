-- Flyway migration: create file_metadata table
CREATE TABLE dbo.file_metadata
(
  id            BIGINT IDENTITY(1,1) PRIMARY KEY,
  file_name     VARCHAR(255)  NOT NULL,
  extension     VARCHAR(32)   NOT NULL,
  file_path     VARCHAR(1024) NOT NULL,
  status        VARCHAR(32)   NOT NULL,
  size          BIGINT        NOT NULL,
  last_modified DATETIME2     NOT NULL,
  checksum      VARCHAR(64)   NOT NULL,
  retry_count INTEGER DEFAULT 0 NOT NULL,
  error_message TEXT
);

CREATE INDEX idx_file_metadata_status_retry ON dbo.file_metadata (status, retry_count);
