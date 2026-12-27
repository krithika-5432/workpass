-- Run through setup-database.ps1, which replaces __APP_PASSWORD__.
CREATE DATABASE IF NOT EXISTS contractor_passport
    CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'passport_app'@'localhost' IDENTIFIED BY '__APP_PASSWORD__';
ALTER USER 'passport_app'@'localhost' IDENTIFIED BY '__APP_PASSWORD__';

-- Only this database, and no right to drop tables.
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON contractor_passport.* TO 'passport_app'@'localhost';
