ALTER TABLE job_postings ADD COLUMN employer_type VARCHAR(40) NOT NULL DEFAULT 'STATE';

UPDATE job_postings
SET employer_type = CASE
    WHEN state_code IS NULL THEN 'CENTRAL'
    ELSE 'STATE'
END;

CREATE TABLE job_posting_locations (
    job_id BIGINT NOT NULL,
    state_code VARCHAR(2) NOT NULL,
    district VARCHAR(100) NOT NULL DEFAULT '',
    PRIMARY KEY (job_id, state_code, district),
    CONSTRAINT fk_job_posting_locations_job FOREIGN KEY (job_id)
        REFERENCES job_postings(id) ON DELETE CASCADE
);

INSERT INTO job_posting_locations(job_id, state_code, district)
SELECT id, state_code, COALESCE(district, '')
FROM job_postings
WHERE state_code IS NOT NULL;

CREATE INDEX idx_job_location_state_district ON job_posting_locations(state_code, district, job_id);
CREATE INDEX idx_job_employer_type ON job_postings(employer_type, active, verified_on);
