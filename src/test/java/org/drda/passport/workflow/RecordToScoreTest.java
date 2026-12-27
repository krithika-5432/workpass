package org.drda.passport.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import jakarta.persistence.EntityManager;

import org.drda.passport.WebTest;
import org.drda.passport.common.IndiaTime;
import org.drda.passport.scoring.ScoreSnapshot;
import org.drda.passport.scoring.ScoreSnapshotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.annotation.Transactional;

/** Follows one record through the website: report, verify, dispute, correct, and the score each time. */
@Transactional
class RecordToScoreTest extends WebTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};

    @Autowired
    private JdbcTemplate db;
    @Autowired
    private EntityManager entities;
    @Autowired
    private ScoreSnapshotRepository snapshots;

    private long contractor;
    private long work;

    /** The ongoing work of Vaigai, in a block of officer1, assigned to engineer2. */
    @BeforeEach
    void findWork() {
        contractor = number("SELECT id FROM contractors WHERE name = 'Vaigai Civil Works'");
        work = number("SELECT id FROM works WHERE title = 'Storm water drain, Alanganallur'");
    }

    @Test
    void onlyAVerifiedReportChangesTheScoreAndAnAcceptedDisputeCorrectsIt() throws Exception {
        assertThat(score()).isEqualByComparingTo("83");
        verify(submit("INSPECTION", "inspectionResult", "SATISFACTORY", "notes", "All good"));
        verify(submit("COMPLETION"));
        BigDecimal before = score();
        assertThat(before).isGreaterThan(new BigDecimal("83"));

        db.update("UPDATE works SET status = 'IN_PROGRESS', finished_on = NULL WHERE id = ?", work);
        entities.clear();
        long delay = submit("DELAY", "delayDays", "60", "reason", "LABOUR", "cause", "CONTRACTOR");
        db.update("UPDATE works SET status = 'COMPLETED', finished_on = ? WHERE id = ?", IndiaTime.today(), work);
        entities.clear();
        assertThat(score()).as("a submitted report changes nothing").isEqualByComparingTo(before);

        verify(delay);
        assertThat(score()).as("a verified delay lowers the score").isLessThan(before);

        mvc.perform(multipart("/reports/" + delay + "/dispute").file(new MockMultipartFile("files", "letter.png",
                        "image/png", PNG)).param("explanation", "It was the flood.").with(as("vaigai")).with(csrf()))
                .andExpect(flash().attributeExists("success"));
        flush();
        long dispute = number("SELECT id FROM disputes WHERE event_id = " + delay);
        assertThat(score()).as("a record under dispute does not lower the score").isEqualByComparingTo(before);
        mvc.perform(get("/contractors/" + contractor).with(as("decision")))
                .andExpect(content().string(containsString("Under dispute")));

        mvc.perform(post("/disputes/" + dispute + "/start").with(as("officer1")).with(csrf()))
                .andExpect(flash().attribute("error", containsString("You verified this record")));
        mvc.perform(post("/disputes/" + dispute + "/start").with(as("officer2")).with(csrf()))
                .andExpect(flash().attributeExists("success"));
        mvc.perform(post("/disputes/" + dispute + "/accept").param("reason", "Rain register checked.")
                        .param("cause", "NATURAL").param("days", "60").param("eventDate", IndiaTime.today().toString())
                        .with(as("officer2")).with(csrf()))
                .andExpect(flash().attributeExists("success"));
        flush();

        assertThat(score()).as("the corrected cause restores the score").isEqualByComparingTo(before);
        assertThat(number("SELECT COUNT(*) FROM performance_events WHERE id = " + delay
                + " AND withdrawn_at IS NOT NULL")).as("the first version is kept").isEqualTo(1);
        assertThat(number("SELECT COUNT(*) FROM audit_logs WHERE action = 'Accepted dispute' AND record_id = "
                + dispute)).isEqualTo(1);
    }

    @Test
    void aRejectedDisputeMakesTheRecordCountAgain() throws Exception {
        verify(submit("INSPECTION", "inspectionResult", "SATISFACTORY", "notes", "All good"));
        long delay = submit("DELAY", "delayDays", "60", "reason", "LABOUR", "cause", "CONTRACTOR");
        verify(delay);
        verify(submit("COMPLETION"));
        BigDecimal lowered = score();

        mvc.perform(multipart("/reports/" + delay + "/dispute").param("explanation", "It was the flood.")
                .with(as("vaigai")).with(csrf())).andExpect(flash().attributeExists("success"));
        flush();
        assertThat(score()).isGreaterThan(lowered);

        long dispute = number("SELECT id FROM disputes WHERE event_id = " + delay);
        mvc.perform(post("/disputes/" + dispute + "/start").with(as("officer2")).with(csrf()));
        mvc.perform(post("/disputes/" + dispute + "/reject").param("reason", "No rain on those days.")
                .with(as("officer2")).with(csrf())).andExpect(flash().attributeExists("success"));
        flush();
        assertThat(score()).as("the record counts again").isEqualByComparingTo(lowered);
    }

    @Test
    void theSecondOfficerIsToldTheReportIsDecided() throws Exception {
        long report = submit("PENALTY", "penaltyAmount", "5000", "penaltyReason", "Late", "orderNumber", "T/1");
        verify(report);
        mvc.perform(post("/verification/" + report + "/return").param("version", "0").param("reason", "Too late")
                .with(as("officer1")).with(csrf()))
                .andExpect(flash().attribute("error", "This report has already been decided."));
    }

    @Test
    void aReportThatChangedAfterItWasOpenedCannotBeVerified() throws Exception {
        long report = submit("PENALTY", "penaltyAmount", "5000", "penaltyReason", "Late", "orderNumber", "T/1");
        mvc.perform(post("/verification/" + report + "/verify").param("version", "99")
                .with(as("officer1")).with(csrf()))
                .andExpect(flash().attribute("error", containsString("changed after you opened it")));
    }

    @Test
    void anIncompleteReportKeepsTheTypedValues() throws Exception {
        mvc.perform(multipart("/works/" + work + "/reports/new").param("type", "PENALTY").param("action", "submit")
                        .param("penaltyReason", "Kept text").param("penaltyAmount", "abc")
                        .with(as("engineer2")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Kept text")))
                .andExpect(content().string(containsString("Enter a number, without commas.")))
                .andExpect(content().string(containsString("Enter the order number.")));
    }

    @Test
    void aDraftMayBeIncomplete() throws Exception {
        long before = number("SELECT COUNT(*) FROM performance_events WHERE status = 'DRAFT'");
        mvc.perform(multipart("/works/" + work + "/reports/new").param("type", "DELAY").param("action", "draft")
                .with(as("engineer2")).with(csrf())).andExpect(flash().attributeExists("success"));
        flush();
        assertThat(number("SELECT COUNT(*) FROM performance_events WHERE status = 'DRAFT'")).isEqualTo(before + 1);
    }

    @Test
    void aProgramRenamedToAPictureIsRefused() throws Exception {
        mvc.perform(multipart("/works/" + work + "/reports/new")
                        .file(new MockMultipartFile("files", "photo.png", "image/png", "MZ program".getBytes()))
                        .param("type", "COMPLETION").param("action", "submit")
                        .param("eventDate", IndiaTime.today().toString()).with(as("engineer2")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("photo.png is not a JPG, PNG or PDF file.")));
    }

    @Test
    void aFileOverFiveMegabytesIsRefused() throws Exception {
        byte[] large = new byte[5 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, large, 0, PNG.length);
        mvc.perform(multipart("/works/" + work + "/reports/new")
                        .file(new MockMultipartFile("files", "large.png", "image/png", large))
                        .param("type", "COMPLETION").param("action", "submit").with(as("engineer2")).with(csrf()))
                .andExpect(content().string(containsString("large.png is larger than 5 MB.")));
    }

    @Test
    void anOldRecordCanNoLongerBeDisputed() throws Exception {
        long old = number("SELECT MIN(id) FROM performance_events WHERE status = 'VERIFIED' AND work_id IN "
                + "(SELECT id FROM works WHERE contractor_id = " + contractor + ")");
        mvc.perform(multipart("/reports/" + old + "/dispute").param("explanation", "Too late").with(as("vaigai"))
                .with(csrf())).andExpect(content().string(containsString("15 days for disputing this record have ended")));
    }

    private long submit(String type, String... fields) throws Exception {
        var request = multipart("/works/" + work + "/reports/new");
        request.param("type", type).param("action", "submit").param("eventDate", IndiaTime.today().toString());
        for (int i = 0; i < fields.length; i += 2) {
            request.param(fields[i], fields[i + 1]);
        }
        mvc.perform(request.with(as("engineer2")).with(csrf())).andExpect(flash().attributeExists("success"));
        flush();
        return number("SELECT MAX(id) FROM performance_events");
    }

    private void verify(long report) throws Exception {
        long version = number("SELECT version FROM performance_events WHERE id = " + report);
        mvc.perform(post("/verification/" + report + "/verify").param("version", String.valueOf(version))
                .with(as("officer1")).with(csrf())).andExpect(flash().attributeExists("success"));
        flush();
    }

    private BigDecimal score() {
        ScoreSnapshot current = snapshots.findByContractorIdAndCurrentTrue(contractor).orElseThrow();
        return current.getScore();
    }

    // Everything runs in one transaction, so saved changes are written and forgotten between steps.
    private void flush() {
        entities.flush();
        entities.clear();
    }

    private long number(String sql) {
        return db.queryForObject(sql, Long.class);
    }
}
