package org.drda.passport.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.drda.passport.WebTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Checks on the server who may open what. Hiding a button is not enough. */
@Transactional
class AccessTest extends WebTest {

    @Autowired
    private JdbcTemplate db;

    @ParameterizedTest
    @ValueSource(strings = {"/", "/scoring-method", "/help", "/about", "/login", "/img/icons.svg"})
    void visitorsCanReadPublicPages(String address) throws Exception {
        mvc.perform(get(address)).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/dashboard", "/contractors", "/contractors/1", "/works", "/reports/1", "/evidence/1",
            "/admin/users", "/summaries/delays/csv", "/verification", "/disputes",
            "/alerts", "/analytics", "/contractors/1/qr.svg", "/contractors/1/card"})
    void visitorsAreSentToSignIn(String address) throws Exception {
        mvc.perform(get(address)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @ParameterizedTest
    @CsvSource({
            "decision,  /admin/users,        403", "decision,  /admin/scoring,       403",
            "decision,  /verification,       403", "decision,  /disputes,            403",
            "decision,  /contractors/new,    403", "decision,  /contractors,         200",
            "decision,  /summaries/delays,   200", "officer1,  /admin/audit,         403",
            "officer1,  /works/new,          403", "officer1,  /verification,        200",
            "engineer1, /contractors,        403", "engineer1, /contractors/1,       403",
            "engineer1, /summaries/delays,   403", "engineer1, /verification,        403",
            "vaigai,    /contractors,        403", "vaigai,    /contractors/compare, 403",
            "vaigai,    /summaries/delays,   403", "vaigai,    /admin/users,         403",
            "admin,     /verification,       403", "admin,     /admin/users,         200"})
    void eachRoleOpensOnlyItsOwnPages(String name, String address, int expected) throws Exception {
        mvc.perform(get(address).with(as(name))).andExpect(status().is(expected));
    }

    @Test
    void aContractorCannotSeeAnotherContractor() throws Exception {
        long other = id("SELECT id FROM contractors WHERE name = 'Periyar Rural Works'");
        long work = id("SELECT MIN(id) FROM works WHERE contractor_id = " + other);
        long report = id("SELECT MIN(id) FROM performance_events WHERE status = 'VERIFIED' AND work_id = " + work);
        long file = id("SELECT MIN(e.id) FROM evidence_files e JOIN performance_events p ON p.id = e.event_id "
                + "WHERE p.work_id = " + work);
        for (String address : new String[] {"/contractors/" + other, "/contractors/" + other + "/score",
                "/works/" + work, "/reports/" + report, "/evidence/" + file, "/disputes/1"}) {
            mvc.perform(get(address).with(as("vaigai"))).andExpect(status().isNotFound());
        }
        mvc.perform(get("/evidence/" + file).with(as("periyar"))).andExpect(status().isOk());
    }

    @Test
    void anEngineerCannotReportOnSomeoneElsesWork() throws Exception {
        long work = id("SELECT MIN(w.id) FROM works w JOIN users u ON u.id = w.engineer_id "
                + "WHERE u.email = 'engineer2@drda.example' AND w.status = 'IN_PROGRESS'");
        mvc.perform(get("/works/" + work).with(as("engineer1"))).andExpect(status().isNotFound());
        mvc.perform(multipart("/works/" + work + "/reports/new").param("type", "DELAY").param("action", "submit")
                .with(as("engineer1")).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void anOfficerCannotDecideAReportOfAnotherBlock() throws Exception {
        long report = id("SELECT MIN(p.id) FROM performance_events p JOIN works w ON w.id = p.work_id "
                + "JOIN blocks b ON b.id = w.block_id WHERE p.status = 'SUBMITTED' AND b.name = 'Usilampatti'");
        mvc.perform(post("/verification/" + report + "/verify").param("version", "0")
                .with(as("officer1")).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void aDraftIsPrivateToItsEngineer() throws Exception {
        long draft = id("SELECT MIN(id) FROM performance_events WHERE status = 'DRAFT'");
        mvc.perform(get("/reports/" + draft).with(as("engineer2"))).andExpect(status().isOk());
        mvc.perform(get("/reports/" + draft).with(as("officer1"))).andExpect(status().isNotFound());
        mvc.perform(get("/reports/" + draft).with(as("admin"))).andExpect(status().isNotFound());
    }

    @Test
    void aFormWithoutTheSecretTokenIsRefused() throws Exception {
        mvc.perform(post("/admin/scoring").with(as("admin"))).andExpect(status().isForbidden());
    }

    @Test
    void publicPagesShowNoRealScores() throws Exception {
        mvc.perform(get("/")).andExpect(content().string(containsString("Example data")))
                .andExpect(content().string(not(containsString("Sri Meenatchi Builders"))));
    }

    @Test
    void pagesCarrySecurityHeaders() throws Exception {
        mvc.perform(get("/"))
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void typedHtmlIsShownAsPlainText() throws Exception {
        db.update("UPDATE works SET title = '<script>alert(1)</script>' ORDER BY id LIMIT 1");
        mvc.perform(get("/works").param("q", "<script>").with(as("admin")))
                .andExpect(content().string(containsString("&lt;script&gt;alert(1)")))
                .andExpect(content().string(not(containsString("<script>alert"))));
    }

    @Test
    void aDeactivatedUserIsSignedOutAtOnce() throws Exception {
        var decision = as("decision");
        users.findByEmailIgnoreCase("decision@drda.example").orElseThrow().setActive(false);
        mvc.perform(get("/dashboard").with(decision)).andExpect(redirectedUrl("/login?ended"));
    }

    private long id(String sql) {
        return db.queryForObject(sql, Long.class);
    }
}
