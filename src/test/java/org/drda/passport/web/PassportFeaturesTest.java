package org.drda.passport.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.drda.passport.WebTest;
import org.drda.passport.contractor.ContractorRepository;
import org.drda.passport.risk.AlertKind;
import org.drda.passport.risk.RiskService;
import org.drda.passport.scoring.LostPoints;
import org.drda.passport.scoring.ScoreExplainer;
import org.drda.passport.scoring.ScoreService;
import org.drda.passport.scoring.ScoreSnapshotRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** QR code, explained score, risk alerts, record trail and block analytics, with the sample data. */
@Transactional
class PassportFeaturesTest extends WebTest {

    @Autowired
    private JdbcTemplate db;
    @Autowired
    private ContractorRepository contractors;
    @Autowired
    private ScoreSnapshotRepository snapshots;
    @Autowired
    private ScoreService scores;
    @Autowired
    private RiskService risks;
    @Value("${app.sample-password}")
    private String samplePassword;

    @Test
    void aScannedCodeOpensThePassportAfterSignIn() throws Exception {
        String code = text("SELECT passport_code FROM contractors WHERE name = 'Vaigai Civil Works'");
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/p/" + code).session(session)).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/login").session(session).with(csrf()).param("email", "decision@drda.example")
                .param("password", samplePassword)).andExpect(redirectedUrl("http://localhost/p/" + code + "?continue"));
        mvc.perform(get("/p/" + code).with(as("decision")))
                .andExpect(redirectedUrl("/contractors/" + id("Vaigai Civil Works")))
                .andExpect(flash().attribute("success", containsString("genuine")));
    }

    @Test
    void otherPagesStillLeadToTheDashboardAfterSignIn() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/works").session(session)).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/login").session(session).with(csrf()).param("email", "decision@drda.example")
                .param("password", samplePassword)).andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void aCodeDoesNotGiveAccessToOthers() throws Exception {
        String code = text("SELECT passport_code FROM contractors WHERE name = 'Periyar Rural Works'");
        mvc.perform(get("/p/" + code).with(as("vaigai"))).andExpect(status().isNotFound());
        mvc.perform(get("/p/" + code).with(as("engineer1"))).andExpect(status().isForbidden());
        mvc.perform(get("/p/0000000000000000").with(as("decision"))).andExpect(status().isNotFound());
        for (String page : List.of("/card", "/qr.svg")) {
            mvc.perform(get("/contractors/" + id("Periyar Rural Works") + page).with(as("vaigai")))
                    .andExpect(status().isNotFound());
        }
    }

    @Test
    void theCodeCanAlsoBeTypedInTheSearch() throws Exception {
        String code = contractors.findById(id("Vaigai Civil Works")).orElseThrow().getPrintedCode();
        mvc.perform(get("/contractors").param("q", code).with(as("decision")))
                .andExpect(content().string(containsString("Vaigai Civil Works")))
                .andExpect(content().string(not(containsString("Periyar Rural Works"))));
    }

    @Test
    void theReasonsAlwaysAddUpToTheLostPoints() {
        assertThat(snapshots.findAllCurrent()).isNotEmpty().allSatisfy(snapshot -> {
            List<LostPoints> reasons = ScoreExplainer.explain(scores.read(snapshot));
            BigDecimal lost = reasons.stream().map(LostPoints::points).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (snapshot.getScore() == null) {
                assertThat(reasons).isEmpty();
            } else {
                assertThat(lost).isEqualByComparingTo(new BigDecimal("100").subtract(snapshot.getScore()));
                assertThat(reasons).allSatisfy(reason -> assertThat(reason.points()).isNotNegative());
            }
        });
    }

    @Test
    void aRecordUnderDisputeIsListedButHasNoReasonLine() throws Exception {
        long report = db.queryForObject("SELECT event_id FROM disputes WHERE status = 'OPEN'", Long.class);
        long contractor = db.queryForObject("SELECT w.contractor_id FROM performance_events p JOIN works w "
                + "ON w.id = p.work_id WHERE p.id = " + report, Long.class);
        assertThat(ScoreExplainer.explain(scores.read(snapshots.findByContractorIdAndCurrentTrue(contractor)
                .orElseThrow()))).noneMatch(reason -> Long.valueOf(report).equals(reason.recordId()));
        mvc.perform(get("/contractors/" + contractor + "/score").with(as("decision")))
                .andExpect(content().string(containsString("Under dispute, not counted now")));
    }

    @Test
    void theSampleDataShowsTheImportantAlerts() {
        List<AlertKind> found = risks.of(contractors.findById(id("Sri Meenatchi Builders")).orElseThrow()).stream()
                .map(listed -> listed.alert().kind()).toList();
        assertThat(found).contains(AlertKind.ABANDONED, AlertKind.REPEATED_DELAYS, AlertKind.REPEATED_DEFECT,
                AlertKind.REUSED_FILE);
        assertThat(risks.of(contractors.findById(id("Keelavasal Constructions")).orElseThrow())).isEmpty();
    }

    @Test
    void anOfficerReviewsAnAlertAndTheScoreStays() throws Exception {
        long contractor = id("Sri Meenatchi Builders");
        String key = risks.of(contractors.findById(contractor).orElseThrow()).getFirst().alert().key();
        BigDecimal before = snapshots.findByContractorIdAndCurrentTrue(contractor).orElseThrow().getScore();

        mvc.perform(review(contractor, key, " ", "officer1")).andExpect(flash().attributeExists("error"));
        mvc.perform(review(contractor, "MADE_UP", "Checked", "officer1")).andExpect(flash().attributeExists("error"));
        mvc.perform(review(contractor, key, "Checked at the site", "admin")).andExpect(status().isForbidden());
        mvc.perform(review(contractor, key, "Checked at the site", "officer1"))
                .andExpect(flash().attributeExists("success"));

        assertThat(risks.of(contractors.findById(contractor).orElseThrow()).getFirst().review().getNote())
                .isEqualTo("Checked at the site");
        assertThat(snapshots.findByContractorIdAndCurrentTrue(contractor).orElseThrow().getScore())
                .isEqualByComparingTo(before);
        mvc.perform(get("/alerts").param("state", "reviewed").with(as("decision")))
                .andExpect(content().string(containsString("Checked at the site")));
    }

    @Test
    void theTrailNamesEveryoneInOrder() throws Exception {
        long report = db.queryForObject("SELECT event_id FROM disputes WHERE status = 'OPEN'", Long.class);
        mvc.perform(get("/reports/" + report).with(as("decision")))
                .andExpect(content().string(stringContainsInOrder("Record trail", "Submitted", "field engineer",
                        "Verified", "reviewing officer", "Disputed", "contractor")));
    }

    @ParameterizedTest
    @CsvSource({"admin, /alerts, 200", "decision, /alerts, 200", "engineer1, /alerts, 403", "vaigai, /alerts, 403",
            "admin, /analytics, 200", "officer1, /analytics, 200", "engineer1, /analytics, 403",
            "vaigai, /analytics, 403"})
    void onlyOfficialsSeeAlertsAndAnalytics(String name, String address, int expected) throws Exception {
        mvc.perform(get(address).with(as(name))).andExpect(status().is(expected));
    }

    @Test
    void aContractorDoesNotSeeRiskAlertsOnTheirPassport() throws Exception {
        long vaigai = id("Vaigai Civil Works");
        mvc.perform(get("/contractors/" + vaigai).with(as("vaigai"))).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Risk alerts"))));
    }

    private RequestBuilder review(long contractor, String key, String note,
                                  String name) {
        return post("/alerts/review").param("contractorId", String.valueOf(contractor)).param("key", key)
                .param("note", note).with(as(name)).with(csrf());
    }

    private long id(String contractor) {
        return db.queryForObject("SELECT id FROM contractors WHERE name = ?", Long.class, contractor);
    }

    private String text(String sql) {
        return db.queryForObject(sql, String.class);
    }
}
