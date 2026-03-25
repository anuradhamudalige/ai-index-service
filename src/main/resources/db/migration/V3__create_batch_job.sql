-- Create batch_job table for tracking async SQL file processing jobs
CREATE TABLE batch_job (
    id BIGINT IDENTITY(1,1) PRIMARY KEY,
    job_id NVARCHAR(36) NOT NULL UNIQUE,
    status NVARCHAR(20) NOT NULL,
    total_files INT,
    processed_files INT,
    successful_files INT,
    failed_files INT,
    error_message NVARCHAR(2000),
    created_at DATETIME2 NOT NULL,
    started_at DATETIME2,
    completed_at DATETIME2,
    max_concurrent_threads INT,
    batch_size INT,
    CONSTRAINT chk_batch_job_status CHECK (status IN ('QUEUED', 'PROCESSING', 'COMPLETED', 'FAILED', 'CANCELLED'))
);

-- Create index on job_id for fast lookups
CREATE INDEX idx_batch_job_job_id ON batch_job(job_id);

-- Create index on status for filtering
CREATE INDEX idx_batch_job_status ON batch_job(status);

-- Create index on created_at for sorting
CREATE INDEX idx_batch_job_created_at ON batch_job(created_at DESC);
