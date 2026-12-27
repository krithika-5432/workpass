CREATE TABLE scoring_versions (
    id                  BIGINT         NOT NULL AUTO_INCREMENT,
    version_number      INT            NOT NULL,
    status              VARCHAR(20)    NOT NULL DEFAULT 'DRAFT',

    -- Weights, in percent
    time_weight         DECIMAL(5, 2)  NOT NULL,
    quality_weight      DECIMAL(5, 2)  NOT NULL,
    completion_weight   DECIMAL(5, 2)  NOT NULL,
    extension_weight    DECIMAL(5, 2)  NOT NULL,
    penalty_weight      DECIMAL(5, 2)  NOT NULL,

    -- How much each problem takes away
    delay_multiplier    DECIMAL(5, 2)  NOT NULL,
    minor_deduction     DECIMAL(5, 2)  NOT NULL,
    major_deduction     DECIMAL(5, 2)  NOT NULL,
    critical_deduction  DECIMAL(5, 2)  NOT NULL,
    fixed_refund        DECIMAL(4, 2)  NOT NULL,
    extension_deduction DECIMAL(5, 2)  NOT NULL,
    penalty_multiplier  DECIMAL(5, 2)  NOT NULL,
    abandoned_work_cap  DECIMAL(5, 2)  NOT NULL,

    -- Larger works count more
    medium_work_from    DECIMAL(15, 2) NOT NULL,
    large_work_above    DECIMAL(15, 2) NOT NULL,
    small_work_factor   DECIMAL(4, 2)  NOT NULL,
    medium_work_factor  DECIMAL(4, 2)  NOT NULL,
    large_work_factor   DECIMAL(4, 2)  NOT NULL,

    -- Older works count less
    recent_under_years  INT            NOT NULL,
    old_above_years     INT            NOT NULL,
    recent_factor       DECIMAL(4, 2)  NOT NULL,
    middle_factor       DECIMAL(4, 2)  NOT NULL,
    old_factor          DECIMAL(4, 2)  NOT NULL,

    -- Grades and flags
    minimum_works       INT            NOT NULL,
    excellent_from      DECIMAL(5, 2)  NOT NULL,
    good_from           DECIMAL(5, 2)  NOT NULL,
    attention_from      DECIMAL(5, 2)  NOT NULL,
    delay_flag_count    INT            NOT NULL,
    delay_flag_months   INT            NOT NULL,
    defect_flag_works   INT            NOT NULL,

    created_by          BIGINT,
    created_at          DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at        DATETIME,
    PRIMARY KEY (id),
    CONSTRAINT uk_scoring_version UNIQUE (version_number),
    CONSTRAINT fk_scoring_user FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_scoring_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),
    CONSTRAINT ck_scoring_weights CHECK (
        time_weight + quality_weight + completion_weight
            + extension_weight + penalty_weight = 100),
    CONSTRAINT ck_scoring_no_negative_weight CHECK (
        LEAST(time_weight, quality_weight, completion_weight,
              extension_weight, penalty_weight) >= 0)
);

CREATE TABLE score_snapshots (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    contractor_id      BIGINT      NOT NULL,
    scoring_version_id BIGINT      NOT NULL,
    -- Empty when there are too few works for a fair score.
    score              DECIMAL(4, 1),
    grade              VARCHAR(20),
    works_used         INT         NOT NULL,
    abandonment_flag   BOOLEAN     NOT NULL DEFAULT FALSE,
    delay_flag         BOOLEAN     NOT NULL DEFAULT FALSE,
    defect_flag        BOOLEAN     NOT NULL DEFAULT FALSE,
    breakdown          JSON        NOT NULL,
    is_current         BOOLEAN     NOT NULL DEFAULT TRUE,
    calculated_at      DATETIME    NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_snapshots_contractor FOREIGN KEY (contractor_id) REFERENCES contractors (id),
    CONSTRAINT fk_snapshots_version FOREIGN KEY (scoring_version_id) REFERENCES scoring_versions (id),
    CONSTRAINT ck_snapshots_score CHECK (score BETWEEN 0 AND 100),
    CONSTRAINT ck_snapshots_grade CHECK (grade IN
        ('EXCELLENT', 'GOOD', 'NEEDS_ATTENTION', 'HIGH_CONCERN')),
    CONSTRAINT ck_snapshots_both CHECK ((score IS NULL) = (grade IS NULL)),
    INDEX ix_snapshots_history (contractor_id, calculated_at)
);

-- One current score for each contractor. Old rows give NULL, and MySQL allows
-- any number of NULLs in a unique index.
CREATE UNIQUE INDEX uk_snapshots_one_current
    ON score_snapshots ((CASE WHEN is_current THEN contractor_id END));

CREATE TABLE notifications (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT       NOT NULL,
    message    VARCHAR(300) NOT NULL,
    link       VARCHAR(200),
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at    DATETIME,
    PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX ix_notifications_user (user_id, read_at, created_at)
);

CREATE TABLE audit_logs (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    -- Empty when the system acted by itself, such as the nightly recalculation.
    user_id     BIGINT,
    action      VARCHAR(60) NOT NULL,
    record_type VARCHAR(40) NOT NULL,
    record_id   BIGINT,
    old_value   TEXT,
    new_value   TEXT,
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_audit_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX ix_audit_record (record_type, record_id),
    INDEX ix_audit_time (created_at)
);
