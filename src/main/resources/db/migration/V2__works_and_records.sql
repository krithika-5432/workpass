CREATE TABLE works (
    id                BIGINT         NOT NULL AUTO_INCREMENT,
    title             VARCHAR(200)   NOT NULL,
    contractor_id     BIGINT         NOT NULL,
    block_id          BIGINT         NOT NULL,
    engineer_id       BIGINT         NOT NULL,
    contract_value    DECIMAL(15, 2) NOT NULL,
    start_date        DATE           NOT NULL,
    original_due_date DATE           NOT NULL,
    current_due_date  DATE           NOT NULL,
    finished_on       DATE,
    progress_percent  INT            NOT NULL DEFAULT 0,
    status            VARCHAR(20)    NOT NULL DEFAULT 'AWARDED',
    version           BIGINT         NOT NULL DEFAULT 0,
    created_at        DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_works_contractor FOREIGN KEY (contractor_id) REFERENCES contractors (id),
    CONSTRAINT fk_works_block FOREIGN KEY (block_id) REFERENCES blocks (id),
    CONSTRAINT fk_works_engineer FOREIGN KEY (engineer_id) REFERENCES users (id),
    CONSTRAINT ck_works_status CHECK (status IN
        ('AWARDED', 'IN_PROGRESS', 'COMPLETED', 'ABANDONED')),
    CONSTRAINT ck_works_value CHECK (contract_value > 0),
    CONSTRAINT ck_works_dates CHECK (original_due_date > start_date
        AND current_due_date >= original_due_date),
    CONSTRAINT ck_works_progress CHECK (progress_percent BETWEEN 0 AND 100),
    INDEX ix_works_status_due (status, current_due_date)
);

CREATE TABLE progress_updates (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    work_id    BIGINT       NOT NULL,
    percent    INT          NOT NULL,
    note       VARCHAR(500) NOT NULL,
    created_by BIGINT       NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_progress_work FOREIGN KEY (work_id) REFERENCES works (id),
    CONSTRAINT fk_progress_user FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_progress_percent CHECK (percent BETWEEN 0 AND 100)
);

-- What every report has in common. The tables after it hold what differs.
CREATE TABLE performance_events (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    work_id           BIGINT        NOT NULL,
    type              VARCHAR(20)   NOT NULL,
    cause             VARCHAR(20),
    status            VARCHAR(20)   NOT NULL DEFAULT 'DRAFT',
    event_date        DATE          NOT NULL,
    description       VARCHAR(2000),
    created_by        BIGINT        NOT NULL,
    created_at        DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_by       BIGINT,
    verified_at       DATETIME,
    return_reason     VARCHAR(1000),
    corrects_event_id BIGINT,
    -- Set when an accepted dispute removes or replaces this record.
    withdrawn_at      DATETIME,
    version           BIGINT        NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_events_work FOREIGN KEY (work_id) REFERENCES works (id),
    CONSTRAINT fk_events_creator FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_events_verifier FOREIGN KEY (verified_by) REFERENCES users (id),
    CONSTRAINT fk_events_corrects FOREIGN KEY (corrects_event_id) REFERENCES performance_events (id),
    CONSTRAINT uk_events_corrects UNIQUE (corrects_event_id),
    CONSTRAINT ck_events_type CHECK (type IN
        ('INSPECTION', 'DELAY', 'EXTENSION', 'PENALTY', 'COMPLETION', 'ABANDONMENT')),
    CONSTRAINT ck_events_cause CHECK (cause IN
        ('CONTRACTOR', 'DEPARTMENT', 'NATURAL', 'OTHER')),
    CONSTRAINT ck_events_status CHECK (status IN
        ('DRAFT', 'SUBMITTED', 'VERIFIED', 'RETURNED')),
    CONSTRAINT ck_events_not_own CHECK (verified_by <> created_by),
    CONSTRAINT ck_events_verified CHECK (status <> 'VERIFIED'
        OR (verified_by IS NOT NULL AND verified_at IS NOT NULL)),
    INDEX ix_events_work_status (work_id, status, type),
    INDEX ix_events_status_type (status, type, event_date)
);

CREATE TABLE inspections (
    event_id BIGINT      NOT NULL,
    result   VARCHAR(20) NOT NULL,
    notes    TEXT        NOT NULL,
    PRIMARY KEY (event_id),
    CONSTRAINT fk_inspections_event FOREIGN KEY (event_id) REFERENCES performance_events (id)
);

CREATE TABLE defects (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    inspection_id     BIGINT       NOT NULL,
    category          VARCHAR(20)  NOT NULL,
    severity          VARCHAR(20)  NOT NULL,
    cause             VARCHAR(20)  NOT NULL DEFAULT 'CONTRACTOR',
    description       VARCHAR(500) NOT NULL,
    fix_due_date      DATE         NOT NULL,
    fixed_on          DATE,
    -- The later inspection that confirmed the fix.
    fix_inspection_id BIGINT,
    PRIMARY KEY (id),
    CONSTRAINT fk_defects_inspection FOREIGN KEY (inspection_id) REFERENCES inspections (event_id),
    CONSTRAINT fk_defects_fix FOREIGN KEY (fix_inspection_id) REFERENCES inspections (event_id),
    CONSTRAINT ck_defects_category CHECK (category IN
        ('MATERIALS', 'WORKMANSHIP', 'STRUCTURAL', 'FINISHING', 'DRAINAGE', 'SAFETY', 'OTHER')),
    CONSTRAINT ck_defects_severity CHECK (severity IN ('MINOR', 'MAJOR', 'CRITICAL')),
    CONSTRAINT ck_defects_cause CHECK (cause IN
        ('CONTRACTOR', 'DEPARTMENT', 'NATURAL', 'OTHER')),
    INDEX ix_defects_category (category)
);

CREATE TABLE delays (
    event_id BIGINT      NOT NULL,
    days     INT         NOT NULL,
    reason   VARCHAR(40) NOT NULL,
    PRIMARY KEY (event_id),
    CONSTRAINT fk_delays_event FOREIGN KEY (event_id) REFERENCES performance_events (id),
    CONSTRAINT ck_delays_days CHECK (days > 0)
);

CREATE TABLE extensions (
    event_id   BIGINT      NOT NULL,
    extra_days INT         NOT NULL,
    reason     VARCHAR(40) NOT NULL,
    PRIMARY KEY (event_id),
    CONSTRAINT fk_extensions_event FOREIGN KEY (event_id) REFERENCES performance_events (id),
    CONSTRAINT ck_extensions_days CHECK (extra_days > 0)
);

CREATE TABLE penalties (
    event_id     BIGINT         NOT NULL,
    amount       DECIMAL(15, 2) NOT NULL,
    reason       VARCHAR(500)   NOT NULL,
    order_number VARCHAR(60)    NOT NULL,
    PRIMARY KEY (event_id),
    CONSTRAINT fk_penalties_event FOREIGN KEY (event_id) REFERENCES performance_events (id),
    CONSTRAINT ck_penalties_amount CHECK (amount > 0)
);

CREATE TABLE disputes (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    event_id        BIGINT      NOT NULL,
    raised_by       BIGINT      NOT NULL,
    explanation     TEXT        NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    decided_by      BIGINT,
    decision_reason TEXT,
    decided_at      DATETIME,
    created_at      DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version         BIGINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_disputes_event UNIQUE (event_id),
    CONSTRAINT fk_disputes_event FOREIGN KEY (event_id) REFERENCES performance_events (id),
    CONSTRAINT fk_disputes_raiser FOREIGN KEY (raised_by) REFERENCES users (id),
    CONSTRAINT fk_disputes_decider FOREIGN KEY (decided_by) REFERENCES users (id),
    CONSTRAINT ck_disputes_status CHECK (status IN
        ('OPEN', 'UNDER_REVIEW', 'ACCEPTED', 'REJECTED')),
    CONSTRAINT ck_disputes_reason CHECK (status NOT IN ('ACCEPTED', 'REJECTED')
        OR (decided_by IS NOT NULL AND decided_at IS NOT NULL AND decision_reason IS NOT NULL)),
    INDEX ix_disputes_status (status, created_at)
);

-- Contractor replies, and the questions and answers inside a dispute.
CREATE TABLE record_messages (
    id         BIGINT   NOT NULL AUTO_INCREMENT,
    event_id   BIGINT   NOT NULL,
    dispute_id BIGINT,
    author_id  BIGINT   NOT NULL,
    body       TEXT     NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_messages_event FOREIGN KEY (event_id) REFERENCES performance_events (id),
    CONSTRAINT fk_messages_dispute FOREIGN KEY (dispute_id) REFERENCES disputes (id),
    CONSTRAINT fk_messages_author FOREIGN KEY (author_id) REFERENCES users (id)
);

CREATE TABLE evidence_files (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    event_id      BIGINT,
    message_id    BIGINT,
    original_name VARCHAR(255) NOT NULL,
    stored_name   VARCHAR(80)  NOT NULL,
    content_type  VARCHAR(50)  NOT NULL,
    size_bytes    BIGINT       NOT NULL,
    uploaded_by   BIGINT       NOT NULL,
    uploaded_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_evidence_stored_name UNIQUE (stored_name),
    CONSTRAINT fk_evidence_event FOREIGN KEY (event_id) REFERENCES performance_events (id),
    CONSTRAINT fk_evidence_message FOREIGN KEY (message_id) REFERENCES record_messages (id),
    CONSTRAINT fk_evidence_user FOREIGN KEY (uploaded_by) REFERENCES users (id),
    -- A file belongs to a report or to a message, never both.
    CONSTRAINT ck_evidence_owner CHECK ((event_id IS NULL) <> (message_id IS NULL)),
    CONSTRAINT ck_evidence_type CHECK (content_type IN
        ('image/jpeg', 'image/png', 'application/pdf')),
    CONSTRAINT ck_evidence_size CHECK (size_bytes BETWEEN 1 AND 5242880)
);
