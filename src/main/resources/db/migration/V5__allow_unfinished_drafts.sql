-- A draft may be saved before every field is filled in.
-- Java checks that all fields are present when the report is submitted.
ALTER TABLE inspections MODIFY result VARCHAR(20) NULL, MODIFY notes TEXT NULL;

ALTER TABLE defects
    MODIFY category VARCHAR(20) NULL,
    MODIFY severity VARCHAR(20) NULL,
    MODIFY description VARCHAR(500) NULL,
    MODIFY fix_due_date DATE NULL;

ALTER TABLE delays MODIFY days INT NULL, MODIFY reason VARCHAR(40) NULL;

ALTER TABLE extensions MODIFY extra_days INT NULL, MODIFY reason VARCHAR(40) NULL;

ALTER TABLE penalties
    MODIFY amount DECIMAL(15, 2) NULL,
    MODIFY reason VARCHAR(500) NULL,
    MODIFY order_number VARCHAR(60) NULL;
