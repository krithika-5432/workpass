package org.drda.passport.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.drda.passport.WebTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class SampleDataTest extends WebTest {

    @Autowired
    private JdbcTemplate db;

    @Test
    void hasTheAmountsAskedFor() {
        assertThat(count("blocks")).isEqualTo(5);
        assertThat(count("contractors")).isEqualTo(8);
        assertThat(count("works")).isEqualTo(30);
        assertThat(count("users WHERE role = 'REVIEWING_OFFICER'")).isEqualTo(2);
        assertThat(count("users WHERE role = 'FIELD_ENGINEER'")).isEqualTo(3);
        assertThat(count("disputes WHERE status = 'OPEN'")).isEqualTo(1);
    }

    @Test
    void hasTheScoresAskedFor() {
        assertThat(current("Vaigai Civil Works").get("score")).hasToString("83.0");
        assertThat(current("Vaigai Civil Works").get("delay_flag")).isEqualTo(false);
        assertThat(current("Thenmalai Contractors").get("score")).isNull();
        assertThat(current("Sri Meenatchi Builders")).containsEntry("grade", "HIGH_CONCERN")
                .containsEntry("abandonment_flag", true).containsEntry("delay_flag", true)
                .containsEntry("defect_flag", true);
        assertThat(current("Periyar Rural Works")).containsEntry("grade", "NEEDS_ATTENTION");
        assertThat(current("Alagar Infra Works")).containsEntry("grade", "GOOD");
        assertThat(current("Keelavasal Constructions")).containsEntry("grade", "EXCELLENT");
    }

    private int count(String what) {
        return db.queryForObject("SELECT COUNT(*) FROM " + what, Integer.class);
    }

    private Map<String, Object> current(String contractor) {
        return db.queryForMap("SELECT s.* FROM score_snapshots s JOIN contractors c ON c.id = s.contractor_id "
                + "WHERE c.name = ? AND s.is_current = 1", contractor);
    }
}
