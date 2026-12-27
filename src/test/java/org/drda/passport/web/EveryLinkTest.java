package org.drda.passport.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.drda.passport.WebTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

/** Opens the dashboard as each role, then every link on every page it finds. None may be broken. */
@Transactional
class EveryLinkTest extends WebTest {

    private static final Pattern LINK = Pattern.compile("(?:href|src)=\"(/[^\"#]*)");
    /** A label, link, button, choice or heading without words is a mistake in the page. */
    private static final Pattern EMPTY = Pattern.compile("<(label|a|button|option|th|h1|h2|legend)\\b[^>]*>\\s*</\\1>");
    private static final int MOST_PAGES = 400;

    @ParameterizedTest
    @ValueSource(strings = {"admin", "engineer1", "engineer2", "officer1", "officer2", "decision", "vaigai", "periyar"})
    void everyLinkOpens(String name) throws Exception {
        var me = as(name);
        Deque<String> toOpen = new ArrayDeque<>(List.of("/dashboard"));
        Set<String> seen = new HashSet<>(toOpen);
        List<String> broken = new ArrayList<>();
        int opened = 0;

        while (!toOpen.isEmpty() && opened < MOST_PAGES) {
            String address = toOpen.poll();
            opened++;
            MockHttpServletResponse response;
            try {
                response = mvc.perform(get(URI.create(address)).with(me)).andReturn().getResponse();
            } catch (Exception e) {
                broken.add(address + " failed: " + rootMessage(e));
                continue;
            }
            if (response.getStatus() >= 400) {
                broken.add(address + " gave " + response.getStatus());
            }
            if (response.getContentType() == null || !response.getContentType().startsWith("text/html")) {
                continue;
            }
            Matcher empty = EMPTY.matcher(response.getContentAsString());
            if (empty.find()) {
                broken.add(address + " has no words in " + empty.group());
            }
            Matcher links = LINK.matcher(response.getContentAsString());
            while (links.find()) {
                String link = HtmlUtils.htmlUnescape(links.group(1)).replace(" ", "%20");
                if (seen.add(link)) {
                    toOpen.add(link);
                }
            }
        }
        assertThat(broken).as("broken links for " + name + " after " + opened + " pages").isEmpty();
        assertThat(opened).isGreaterThan(20);
    }

    private static String rootMessage(Throwable e) {
        Throwable cause = e;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getClass().getSimpleName() + ": " + cause.getMessage();
    }
}
