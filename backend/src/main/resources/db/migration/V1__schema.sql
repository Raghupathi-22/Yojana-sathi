CREATE TABLE schemes (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    code                VARCHAR(60)   NOT NULL UNIQUE,
    name                VARCHAR(200)  NOT NULL,
    short_description   VARCHAR(500)  NOT NULL,
    details             TEXT,
    category            VARCHAR(40)   NOT NULL,
    level               VARCHAR(20)   NOT NULL,
    state_code          VARCHAR(5),
    benefit_type        VARCHAR(30)   NOT NULL,
    benefit_amount      BIGINT,
    benefit_text        VARCHAR(500)  NOT NULL,
    documents           TEXT,
    how_to_apply        TEXT,
    official_url        VARCHAR(500),
    min_age             INT,
    max_age             INT,
    max_annual_income   BIGINT,
    gender              VARCHAR(10)   NOT NULL DEFAULT 'ANY',
    occupations         VARCHAR(300),
    social_categories   VARCHAR(100),
    area_type           VARCHAR(10)   NOT NULL DEFAULT 'ANY',
    requires_disability BOOLEAN       NOT NULL DEFAULT FALSE,
    active              BOOLEAN       NOT NULL DEFAULT TRUE,
    last_verified_on    DATE,
    created_at          DATETIME      NOT NULL,
    updated_at          DATETIME      NOT NULL
);

CREATE INDEX idx_schemes_active ON schemes (active);
CREATE INDEX idx_schemes_state ON schemes (state_code);

CREATE TABLE benefit_applications (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    tracking_code      VARCHAR(20)  NOT NULL UNIQUE,
    scheme_id          BIGINT       NOT NULL,
    full_name          VARCHAR(120) NOT NULL,
    phone              VARCHAR(15)  NOT NULL,
    state_code         VARCHAR(5)   NOT NULL,
    district           VARCHAR(80)  NOT NULL,
    preferred_language VARCHAR(5)   NOT NULL DEFAULT 'en',
    consent_given      BOOLEAN      NOT NULL,
    status             VARCHAR(20)  NOT NULL,
    admin_notes        VARCHAR(1000),
    created_at         DATETIME     NOT NULL,
    updated_at         DATETIME     NOT NULL,
    CONSTRAINT fk_application_scheme FOREIGN KEY (scheme_id) REFERENCES schemes (id)
);

CREATE INDEX idx_applications_status ON benefit_applications (status);

-- Anonymous log of eligibility checks (no name/phone) for admin analytics
CREATE TABLE eligibility_checks (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    state_code     VARCHAR(5),
    occupation     VARCHAR(30),
    age_band       VARCHAR(10),
    channel        VARCHAR(10)  NOT NULL,
    matched_count  INT          NOT NULL,
    created_at     DATETIME     NOT NULL
);

CREATE INDEX idx_checks_created ON eligibility_checks (created_at);
