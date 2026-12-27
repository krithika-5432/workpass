-- Contractors come first because a contractor's user account points to them.
CREATE TABLE contractors (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    name                VARCHAR(150) NOT NULL,
    name_tamil          VARCHAR(150),
    registration_number VARCHAR(40)  NOT NULL,
    contractor_class    VARCHAR(20)  NOT NULL,
    active              BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_contractors_registration UNIQUE (registration_number),
    INDEX ix_contractors_name (name)
);

CREATE TABLE users (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    name                 VARCHAR(100) NOT NULL,
    email                VARCHAR(190) NOT NULL,
    password_hash        VARCHAR(100) NOT NULL,
    role                 VARCHAR(30)  NOT NULL,
    contractor_id        BIGINT,
    active               BOOLEAN      NOT NULL DEFAULT TRUE,
    must_change_password BOOLEAN      NOT NULL DEFAULT FALSE,
    failed_attempts      INT          NOT NULL DEFAULT 0,
    locked_until         DATETIME,
    created_at           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT fk_users_contractor FOREIGN KEY (contractor_id) REFERENCES contractors (id),
    CONSTRAINT ck_users_role CHECK (role IN
        ('ADMIN', 'FIELD_ENGINEER', 'REVIEWING_OFFICER', 'DECISION_OFFICER', 'CONTRACTOR')),
    -- A contractor account must name its contractor. Other accounts must not.
    CONSTRAINT ck_users_contractor CHECK ((role = 'CONTRACTOR') = (contractor_id IS NOT NULL))
);

CREATE TABLE blocks (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    name                 VARCHAR(100) NOT NULL,
    reviewing_officer_id BIGINT,
    PRIMARY KEY (id),
    CONSTRAINT uk_blocks_name UNIQUE (name),
    CONSTRAINT fk_blocks_officer FOREIGN KEY (reviewing_officer_id) REFERENCES users (id)
);
