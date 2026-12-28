-- The bytes of each evidence file. Keeping them in the database means one backup
-- holds everything, and a host that empties its folders on restart loses nothing.
CREATE TABLE evidence_contents (
    evidence_id BIGINT     NOT NULL,
    content     MEDIUMBLOB NOT NULL,
    PRIMARY KEY (evidence_id),
    CONSTRAINT fk_evidence_contents_file FOREIGN KEY (evidence_id)
        REFERENCES evidence_files (id) ON DELETE CASCADE
);
