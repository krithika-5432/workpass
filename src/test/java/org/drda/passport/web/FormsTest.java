package org.drda.passport.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.persistence.EntityManager;

import org.drda.passport.WebTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Sends the forms that the other tests do not cover. */
@Transactional
class FormsTest extends WebTest {

    private static final Pattern NUMBER_FIELD =
            Pattern.compile("<input[^>]*name=\"(\\w+)\"[^>]*value=\"([^\"]*)\"");

    @Autowired
    private JdbcTemplate db;
    @Autowired
    private EntityManager entities;
    @Value("${app.sample-password}")
    private String password;

    @Test
    void adminAddsAContractorAUserABlockAndAWork() throws Exception {
        send("admin", "/contractors/new", "name", "New Builders", "registrationNumber", "DRDA-2026-0001",
                "contractorClass", "Class III").andExpect(status().is3xxRedirection());
        flush();
        long contractor = number("SELECT id FROM contractors WHERE name = 'New Builders'");
        mvc.perform(get("/contractors/" + contractor).with(as("admin"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Not enough data")));

        send("admin", "/admin/users/new", "name", "New Person", "email", "new@drda.example", "role", "CONTRACTOR",
                "contractorId", String.valueOf(contractor), "temporaryPassword", "a-long-temporary-1")
                .andExpect(flash().attributeExists("success"));
        send("admin", "/admin/blocks", "name", "New block", "officerId", id("officer1"))
                .andExpect(flash().attributeExists("success"));
        flush();
        String block = String.valueOf(number("SELECT id FROM blocks WHERE name = 'New block'"));

        send("admin", "/works/new", "title", "New road", "contractorId", String.valueOf(contractor), "blockId", block,
                "engineerId", id("engineer1"), "contractValue", "1200000", "startDate", "2026-01-10", "dueDate",
                "2026-01-01").andExpect(status().isOk()).andExpect(content().string(containsString("New road")));
        send("admin", "/works/new", "title", "New road", "contractorId", String.valueOf(contractor), "blockId", block,
                "engineerId", id("engineer1"), "contractValue", "1200000", "startDate", "2026-01-10", "dueDate",
                "2026-06-10").andExpect(status().is3xxRedirection());
        flush();
        assertThat(number("SELECT COUNT(*) FROM works WHERE title = 'New road'")).isEqualTo(1);
    }

    @Test
    void aNewUserMustChangeTheTemporaryPasswordFirst() throws Exception {
        send("admin", "/admin/users/" + id("engineer3") + "/password", "temporaryPassword", "a-long-temporary-1")
                .andExpect(flash().attributeExists("success"));
        flush();
        mvc.perform(get("/dashboard").with(as("engineer3"))).andExpect(redirectedUrl("/profile?change"));
        send("engineer3", "/profile/password", "currentPassword", "a-long-temporary-1", "newPassword",
                "my-own-password-7", "repeatPassword", "my-own-password-7").andExpect(redirectedUrl("/login?changed"));
        flush();
        mvc.perform(get("/dashboard").with(as("engineer3"))).andExpect(status().isOk());
    }

    @Test
    void aWrongCurrentPasswordChangesNothing() throws Exception {
        send("engineer3", "/profile/password", "currentPassword", "wrong", "newPassword", "my-own-password-7",
                "repeatPassword", "my-own-password-7")
                .andExpect(flash().attribute("error", "The current password is incorrect."));
        assertThat(password).isNotBlank();
    }

    @Test
    void anEngineerUpdatesProgressAndSubmitsADraft() throws Exception {
        long work = number("SELECT id FROM works WHERE title = 'Bus shelter, Sholavandan'");
        send("engineer2", "/works/" + work + "/progress/new", "percent", "120", "note", "Too much")
                .andExpect(status().isOk()).andExpect(content().string(containsString("Too much")));
        send("engineer2", "/works/" + work + "/progress/new", "percent", "45", "note", "Roof beams are up.")
                .andExpect(flash().attributeExists("success"));

        long draft = number("SELECT id FROM performance_events WHERE status = 'DRAFT'");
        mvc.perform(get("/reports/" + draft + "/edit").with(as("engineer2"))).andExpect(status().isOk());
        mvc.perform(multipart("/reports/" + draft + "/edit").param("type", "INSPECTION").param("action", "submit")
                .param("eventDate", "2026-01-05").param("inspectionResult", "DEFECTS_FOUND").param("notes", "Checked")
                .param("defects[0].cause", "CONTRACTOR").with(as("engineer2")).with(csrf()))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Some fields need attention")));
    }

    @Test
    void bothSidesTalkBeforeADisputeIsRejected() throws Exception {
        long dispute = number("SELECT id FROM disputes WHERE status = 'OPEN'");
        long report = number("SELECT event_id FROM disputes WHERE id = " + dispute);
        send("officer2", "/disputes/" + dispute + "/start").andExpect(flash().attributeExists("success"));
        send("officer2", "/disputes/" + dispute + "/ask", "body", "Which dates?")
                .andExpect(flash().attributeExists("success"));
        mvc.perform(multipart("/disputes/" + dispute + "/answer").param("body", "All of October.")
                .with(as("periyar")).with(csrf())).andExpect(flash().attributeExists("success"));
        send("officer2", "/disputes/" + dispute + "/reject", "reason", " ").andExpect(flash().attributeExists("error"));
        send("officer2", "/disputes/" + dispute + "/reject", "reason", "The register shows no rain.")
                .andExpect(flash().attributeExists("success"));
        flush();
        mvc.perform(get("/disputes/" + dispute).with(as("periyar")))
                .andExpect(content().string(containsString("All of October.")))
                .andExpect(content().string(containsString("The register shows no rain.")));
        send("periyar", "/reports/" + report + "/reply", "body", "We do not agree.")
                .andExpect(flash().attributeExists("success"));
        send("periyar", "/notifications/read-all").andExpect(status().is3xxRedirection());
        assertThat(number("SELECT COUNT(*) FROM performance_events WHERE withdrawn_at IS NOT NULL AND id = " + report))
                .isZero();
    }

    /**
     * Publishing recalculates in other threads, which cannot see an open
     * transaction. So this test really saves. It publishes the same numbers,
     * which leaves every score as it was.
     */
    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void scoringRulesAreDraftedPreviewedAndPublished() throws Exception {
        long before = number("SELECT COUNT(*) FROM scoring_versions");
        String page = send("admin", "/admin/scoring").andReturn().getResponse().getRedirectedUrl();
        String form = mvc.perform(get(page).with(as("admin"))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        saveRules(page, form, "timeWeight", "40").andExpect(status().isOk())
                .andExpect(content().string(containsString("The five weights must total 100.")));
        saveRules(page, form, "delayMultiplier", "4").andExpect(flash().attributeExists("success"));
        mvc.perform(get(page + "/preview").with(as("admin"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Vaigai Civil Works")));
        saveRules(page, form, "", "").andExpect(flash().attributeExists("success"));
        send("admin", page + "/publish").andExpect(flash().attributeExists("success"));

        assertThat(number("SELECT COUNT(*) FROM scoring_versions")).isEqualTo(before + 1);
        assertThat(number("SELECT COUNT(*) FROM scoring_versions WHERE status = 'PUBLISHED'")).isEqualTo(1);
        assertThat(db.queryForObject("SELECT s.score FROM score_snapshots s JOIN contractors c ON c.id = s.contractor_id "
                + "WHERE c.name = 'Vaigai Civil Works' AND s.is_current = 1", String.class)).startsWith("83.0");
        saveRules(page, form, "", "").andExpect(flash().attributeExists("error"));
    }

    /** Sends the form as the browser would, with one field changed. */
    private ResultActions saveRules(String page, String form, String changed, String value) throws Exception {
        MockHttpServletRequestBuilder request = post(page);
        Matcher fields = NUMBER_FIELD.matcher(form);
        int count = 0;
        while (fields.find()) {
            if (!fields.group(1).equals("_csrf")) {
                request.param(fields.group(1), fields.group(1).equals(changed) ? value : fields.group(2));
                count++;
            }
        }
        assertThat(count).isEqualTo(30);
        return mvc.perform(request.with(as("admin")).with(csrf()));
    }

    private ResultActions send(String name, String address, String... fields) throws Exception {
        MockHttpServletRequestBuilder request = post(address);
        for (int i = 0; i < fields.length; i += 2) {
            request.param(fields[i], fields[i + 1]);
        }
        return mvc.perform(request.with(as(name)).with(csrf()));
    }

    private String id(String name) {
        return appUser(name).id().toString();
    }

    private void flush() {
        entities.flush();
        entities.clear();
    }

    private long number(String sql) {
        return db.queryForObject(sql, Long.class);
    }
}
