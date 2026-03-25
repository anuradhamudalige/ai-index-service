-- Flyway migration: create sql_metadata table
CREATE TABLE dbo.sql_metadata
(
  id                   BIGINT PRIMARY KEY IDENTITY(1,1),
  file_metadata_id     BIGINT NOT NULL,
  entity_type          VARCHAR(255),
  entity_name          VARCHAR(500),
  [schema]             VARCHAR(255),
  operation            VARCHAR(50),
  referenced_objects   TEXT,
  columns              TEXT,
  referenced_columns   TEXT,
  business_description TEXT,
  sql_text             TEXT,
  status               VARCHAR(20) DEFAULT 'QUEUED',
  error_message        TEXT,
  created_at           DATETIME2   DEFAULT SYSDATETIME(),
  updated_at           DATETIME2   DEFAULT SYSDATETIME(),
  CONSTRAINT fk_file_metadata FOREIGN KEY (file_metadata_id) REFERENCES dbo.file_metadata (id)
);

CREATE INDEX idx_sql_metadata_status ON dbo.sql_metadata (status);
CREATE INDEX idx_sql_metadata_file_metadata_id ON dbo.sql_metadata (file_metadata_id);
CREATE INDEX idx_sql_metadata_file_metadata_id_status ON dbo.sql_metadata (file_metadata_id, status);

