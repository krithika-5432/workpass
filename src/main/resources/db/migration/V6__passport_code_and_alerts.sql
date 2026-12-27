-- The code inside a contractor's QR code. It is random, so it cannot be guessed
-- from another contractor's code.
ALTER TABLE contractors ADD COLUMN passport_code CHAR(16);
UPDATE contractors SET passport_code = HEX(RANDOM_BYTES(8));
ALTER TABLE contractors
    MODIFY passport_code CHAR(16) NOT NULL,
    ADD CONSTRAINT uk_contractors_passport_code UNIQUE (passport_code);

-- The fingerprint of a file. Two equal files have the same fingerprint, so a
-- photo that is used again can be found. Files stored before this change have none.
ALTER TABLE evidence_files
    ADD COLUMN sha256 CHAR(64),
    ADD INDEX ix_evidence_sha256 (sha256);

-- What an official found after looking at a risk alert. The alerts themselves
-- are worked out from the records and are not stored.
CREATE TABLE alert_reviews (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    contractor_id BIGINT        NOT NULL,
    alert_key     VARCHAR(80)   NOT NULL,
    note          VARCHAR(1000) NOT NULL,
    reviewed_by   BIGINT        NOT NULL,
    reviewed_at   DATETIME      NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_alert_reviews_contractor FOREIGN KEY (contractor_id) REFERENCES contractors (id),
    CONSTRAINT fk_alert_reviews_user FOREIGN KEY (reviewed_by) REFERENCES users (id),
    INDEX ix_alert_reviews_key (contractor_id, alert_key)
);
