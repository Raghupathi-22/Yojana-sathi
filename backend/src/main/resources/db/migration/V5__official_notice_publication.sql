ALTER TABLE job_postings ADD COLUMN district VARCHAR(100);
ALTER TABLE job_postings ADD COLUMN job_category VARCHAR(80);
ALTER TABLE job_postings ADD COLUMN employment_type VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN';
ALTER TABLE job_postings ADD COLUMN source_name VARCHAR(180);
ALTER TABLE job_postings ADD COLUMN last_synced_at DATETIME;
ALTER TABLE job_postings ADD COLUMN publication_status VARCHAR(40) NOT NULL DEFAULT 'UNDER_REVIEW';
ALTER TABLE job_postings ADD COLUMN official_identity CHAR(64);

ALTER TABLE official_sync_runs ADD COLUMN imported_count INT NOT NULL DEFAULT 0;
ALTER TABLE official_sync_runs ADD COLUMN published_count INT NOT NULL DEFAULT 0;
ALTER TABLE official_sync_runs ADD COLUMN pending_count INT NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX uq_job_official_identity ON job_postings (official_identity);
CREATE INDEX idx_job_state_district ON job_postings (state_code, district, active);
CREATE INDEX idx_job_category_type ON job_postings (job_category, employment_type, active);
CREATE INDEX idx_job_deadline_status ON job_postings (deadline, publication_status, active);
CREATE INDEX idx_scheme_public_category ON schemes (active, last_verified_on, category, state_code);

UPDATE job_postings
SET publication_status = CASE
    WHEN active = TRUE AND verified_on IS NOT NULL THEN 'DETAILS_VERIFIED'
    ELSE 'UNDER_REVIEW'
END;
