CREATE TABLE job_postings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(300) NOT NULL,
    organization VARCHAR(200) NOT NULL,
    state_code VARCHAR(5),
    notification_number VARCHAR(100),
    vacancies INT,
    qualification VARCHAR(500),
    age_requirements VARCHAR(300),
    pay_scale VARCHAR(200),
    application_fee VARCHAR(200),
    start_date DATE,
    deadline DATE,
    selection_process TEXT,
    details TEXT,
    official_url VARCHAR(700) NOT NULL,
    apply_url VARCHAR(700),
    verified_on DATE,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME NOT NULL
);
CREATE INDEX idx_job_scope ON job_postings (active,state_code,deadline);

CREATE TABLE official_updates (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fingerprint VARCHAR(64) NOT NULL UNIQUE,
    kind VARCHAR(20) NOT NULL,
    source_name VARCHAR(180) NOT NULL,
    state_code VARCHAR(5),
    title VARCHAR(500) NOT NULL,
    official_url VARCHAR(700) NOT NULL,
    discovered_at DATETIME NOT NULL,
    review_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
);
CREATE TABLE official_sync_runs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_name VARCHAR(180) NOT NULL,
    checked_at DATETIME NOT NULL,
    result VARCHAR(20) NOT NULL,
    discovered_count INT NOT NULL,
    note VARCHAR(500)
);
CREATE TABLE official_sync_lock (
    id INT PRIMARY KEY,
    lease_until DATETIME NOT NULL
);
INSERT INTO official_sync_lock (id,lease_until) VALUES (1,'2000-01-01 00:00:00');
