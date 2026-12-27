package org.drda.passport.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Starts the whole application against a real, temporary MySQL in Docker.
 * Each test is rolled back, so tests cannot affect one another.
 */
@SpringBootTest(properties = "app.upload-dir=target/test-uploads")
@Testcontainers
@Transactional
class DatabaseTest {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.0");

    @Autowired
    private JdbcTemplate db;

    private long engineerId;
    private long officerId;
    private long contractorId;
    private long workId;

    @BeforeEach
    void addOneWork() {
        contractorId = insert("INSERT INTO contractors (name, registration_number, contractor_class, passport_code) "
                + "VALUES ('Test Builders', 'TEST-001', 'Class I', 'AAAA')");
        engineerId = insert("INSERT INTO users (name, email, password_hash, role) "
                + "VALUES ('Engineer', 'engineer@example.test', 'x', 'FIELD_ENGINEER')");
        officerId = insert("INSERT INTO users (name, email, password_hash, role) "
                + "VALUES ('Officer', 'officer@example.test', 'x', 'REVIEWING_OFFICER')");
        long blockId = insert("INSERT INTO blocks (name, reviewing_officer_id) VALUES ('Test block', ?)",
                officerId);
        workId = insert("INSERT INTO works (title, contractor_id, block_id, engineer_id, contract_value, "
                + "start_date, original_due_date, current_due_date) "
                + "VALUES ('Test road', ?, ?, ?, 1250000.00, '2026-01-01', '2026-06-01', '2026-06-01')",
                contractorId, blockId, engineerId);
    }

    @Test
    void flywayCreatesAllNineteenTables() {
        Integer tables = db.queryForObject("SELECT COUNT(*) FROM information_schema.tables "
                + "WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'", Integer.class);
        assertThat(tables).isEqualTo(19);
    }

    @Test
    void firstScoringVersionIsPublishedAndTotalsOneHundred() {
        BigDecimal total = db.queryForObject("SELECT time_weight + quality_weight + completion_weight "
                + "+ extension_weight + penalty_weight FROM scoring_versions WHERE status = 'PUBLISHED'",
                BigDecimal.class);
        assertThat(total).isEqualByComparingTo("100");
    }

    @Test
    void weightsMustTotalOneHundred() {
        assertRefused("ck_scoring_weights", "UPDATE scoring_versions SET time_weight = 31");
    }

    @Test
    void registrationNumberCannotRepeat() {
        assertRefused("uk_contractors_registration", "INSERT INTO contractors "
                + "(name, registration_number, contractor_class, passport_code) VALUES ('Copy', 'TEST-001', 'Class I', 'BBBB')");
    }

    @Test
    void officerCanVerifyAnEngineersReport() {
        long eventId = insertSubmittedDelay();
        int changed = db.update("UPDATE performance_events SET status = 'VERIFIED', verified_by = ?, "
                + "verified_at = NOW() WHERE id = ?", officerId, eventId);
        assertThat(changed).isEqualTo(1);
    }

    @Test
    void nobodyCanVerifyTheirOwnReport() {
        long eventId = insertSubmittedDelay();
        assertRefused("ck_events_not_own", "UPDATE performance_events SET status = 'VERIFIED', "
                + "verified_by = ?, verified_at = NOW() WHERE id = ?", engineerId, eventId);
    }

    @Test
    void reportCannotBeVerifiedWithoutAnOfficer() {
        long eventId = insertSubmittedDelay();
        assertRefused("ck_events_verified",
                "UPDATE performance_events SET status = 'VERIFIED' WHERE id = ?", eventId);
    }

    @Test
    void contractorHasOnlyOneCurrentScoreButManyOldOnes() {
        insertScore(false);
        insertScore(false);
        insertScore(true);
        assertThatThrownBy(() -> insertScore(true)).hasMessageContaining("uk_snapshots_one_current");
    }

    @Test
    void contractorWithWorksCannotBeDeleted() {
        assertRefused("fk_works_contractor", "DELETE FROM contractors WHERE id = ?", contractorId);
    }

    private long insertSubmittedDelay() {
        return insert("INSERT INTO performance_events (work_id, type, cause, status, event_date, created_by) "
                + "VALUES (?, 'DELAY', 'CONTRACTOR', 'SUBMITTED', '2026-06-10', ?)", workId, engineerId);
    }

    private void insertScore(boolean current) {
        db.update("INSERT INTO score_snapshots (contractor_id, scoring_version_id, works_used, breakdown, "
                + "is_current, calculated_at) SELECT ?, id, 0, '{}', ?, NOW() FROM scoring_versions "
                + "WHERE version_number = 1", contractorId, current);
    }

    private long insert(String sql, Object... values) {
        db.update(sql, values);
        return db.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private void assertRefused(String ruleName, String sql, Object... values) {
        assertThatThrownBy(() -> db.update(sql, values)).hasMessageContaining(ruleName);
    }
}
